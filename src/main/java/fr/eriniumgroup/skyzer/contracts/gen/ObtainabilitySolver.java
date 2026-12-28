package fr.eriniumgroup.skyzer.contracts.gen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;

import fr.eriniumgroup.skyzer.contracts.draw.DifficultyScale;

/**
 * Objets qu'un joueur de survie peut obtenir, et à quelle profondeur (point fixe, §11.2) : celle de son origine, plus
 * une par recette. Les boss
 * invocables débloquent leurs butins, qui peuvent débloquer d'autres recettes : la boucle les reprend.
 */
public final class ObtainabilitySolver {

    public record Obtainability(Map<String, Integer> depth, Set<String> brokenOnly, Set<String> naturalBlocks,
                                Set<String> lootOnly, Map<String, String> origin) {}

    private ObtainabilitySolver() {}

    public static Obtainability solve(ContentSnapshot s, FilterConfig cfg) {
        return solve(s, cfg, Set.of(), Origins.NONE, null);
    }

    /** {@code lockedBlocks} : blocs qui ne sont pas naturels pour ce calcul, même s'ils portent un tag naturel. */
    static Obtainability solve(ContentSnapshot s, FilterConfig cfg, Set<String> lockedBlocks, Origins from,
                               @Nullable DifficultyConfig diff) {
        Set<String> natural = naturalBlocks(s, cfg);
        natural.removeAll(lockedBlocks);
        Depths depth = new Depths();
        Set<String> notOnlyLoot = new HashSet<>();

        Map<String, LootSource> tables = new HashMap<>();
        s.loot().forEach(l -> tables.put(l.table(), l));

        List<LootSource> blockTables = new ArrayList<>();
        List<LootSource> entityTables = new ArrayList<>();
        for (LootSource l : s.loot()) {
            switch (l.kind()) {
                case CHEST, GAMEPLAY, ARCHAEOLOGY, OTHER -> {
                    int d = l.kind() == LootKind.GAMEPLAY ? from.gameplay() : from.chest();
                    drops(s, tables, l).forEach(i -> depth.lower(i, d, "loot " + l.table()));
                }
                case FISHING -> {
                    // chaque sous-table (poissons, trésors, déchets) compte pour elle-même
                    int d = l.table().contains("treasure") ? from.treasure() : 0;
                    direct(s, l).forEach(i -> depth.lower(i, d, "fishing " + l.table()));
                    drops(s, tables, l).forEach(i -> depth.lower(i, from.treasure(), "fishing " + l.table()));
                }
                case BLOCK -> blockTables.add(l);
                case ENTITY -> entityTables.add(l);
            }
        }
        for (String item : s.tradeResults()) {
            depth.lower(item, from.trade(), "trade");
            notOnlyLoot.add(item);
        }
        for (LootSource l : blockTables) {
            if (l.owner() != null && natural.contains(l.owner())) {
                int d = from.natural(s, l.owner());
                for (String item : drops(s, tables, l)) {
                    depth.lower(item, d, "block " + l.owner());
                    notOnlyLoot.add(item);
                }
            }
        }

        Set<RecipeEntry> brokenRecipes = new HashSet<>();
        for (RecipeEntry r : s.recipes()) {
            for (InputSpec in : r.inputs()) {
                if ((in instanceof InputSpec.ItemTag t && s.itemTags().getOrDefault(t.tag(), Set.of()).isEmpty())
                        || (in instanceof InputSpec.Items i && i.ids().isEmpty())) {
                    brokenRecipes.add(r);
                }
            }
        }
        List<RecipeEntry> pending = new ArrayList<>(s.recipes());
        pending.removeIf(brokenRecipes::contains);

        Set<LootSource> usedMobs = new HashSet<>();
        boolean changed = true;
        while (changed) {
            changed = false;
            // butins des mobs trouvables, y compris les boss devenus invocables
            FindabilitySolver.Findability f = FindabilitySolver.solve(s, cfg, depth.value::containsKey);
            for (LootSource l : entityTables) {
                if (l.owner() != null && f.entities().contains(l.owner()) && usedMobs.add(l)) {
                    int d = mob(s, f, l.owner(), from, diff);
                    for (String item : drops(s, tables, l)) {
                        changed |= depth.lower(item, d, "mob " + l.owner());
                        notOnlyLoot.add(item);
                    }
                }
            }
            for (RecipeEntry r : pending) {
                int d = recipeDepth(s, r, depth.value);
                if (d < 0) {
                    continue;
                }
                for (String out : r.outputs()) {
                    changed |= depth.lower(out, d, "recipe " + r.id());
                    notOnlyLoot.add(out);
                }
            }
            // blocs non naturels dont l'objet est obtenable
            for (LootSource l : blockTables) {
                if (l.owner() == null || natural.contains(l.owner())) {
                    continue;
                }
                String blockItem = s.blockItem().get(l.owner());
                Integer d = blockItem == null ? null : depth.value.get(blockItem);
                if (d == null) {
                    continue;
                }
                for (String item : drops(s, tables, l)) {
                    changed |= depth.lower(item, d, "block " + l.owner());
                    // reposer puis recasser son propre bloc n'est pas une source
                    if (!item.equals(blockItem)) {
                        notOnlyLoot.add(item);
                    }
                }
            }
        }

        Set<String> brokenOut = new HashSet<>();
        brokenRecipes.forEach(r -> brokenOut.addAll(r.outputs()));
        Set<String> validOut = new HashSet<>();
        pending.forEach(r -> validOut.addAll(r.outputs()));
        Set<String> brokenOnly = new LinkedHashSet<>();
        for (String out : brokenOut) {
            if (!validOut.contains(out) && !depth.value.containsKey(out)) {
                brokenOnly.add(out);
            }
        }
        Set<String> lootOnly = new LinkedHashSet<>(depth.value.keySet());
        lootOnly.removeAll(notOnlyLoot);
        return new Obtainability(depth.value, brokenOnly, natural, lootOnly, depth.origin);
    }

    /** La plus petite profondeur connue de chaque objet, et la source qui l'a donnée. */
    private static final class Depths {
        final Map<String, Integer> value = new HashMap<>();
        final Map<String, String> origin = new HashMap<>();

        boolean lower(String item, int d, String source) {
            Integer cur = value.get(item);
            if (cur != null && d >= cur) {
                return false;
            }
            value.put(item, d);
            origin.put(item, source);
            return true;
        }
    }

    /** Ce que laisse un monstre vaut ce que vaut sa chasse. */
    private static int mob(ContentSnapshot s, FindabilitySolver.Findability f, String id, Origins from,
                           @Nullable DifficultyConfig diff) {
        if (f.bosses().contains(id)) {
            return from.boss();
        }
        WorldInfo.EntityInfo info = s.world().entities().get(id);
        if (!from.monsters() || diff == null || info == null || !"MONSTER".equals(info.category())) {
            return 0;
        }
        return DifficultyScale.ofMonster(diff, info.health(), info.share()).ordinal() * 2;
    }

    /** Objets d'une table seule, sans suivre ses références. */
    private static Set<String> direct(ContentSnapshot s, LootSource l) {
        Set<String> out = new LinkedHashSet<>(l.items());
        l.tags().forEach(t -> out.addAll(s.itemTags().getOrDefault(t, Set.of())));
        return out;
    }

    /** -1 : au moins une entrée n'est pas encore obtenable. */
    private static int recipeDepth(ContentSnapshot s, RecipeEntry r, Map<String, Integer> depth) {
        int max = 0;
        for (InputSpec in : r.inputs()) {
            Set<String> alternatives;
            if (in instanceof InputSpec.Items i) {
                alternatives = i.ids();
            } else if (in instanceof InputSpec.ItemTag t) {
                alternatives = s.itemTags().getOrDefault(t.tag(), Set.of());
            } else {
                continue;
            }
            int best = -1;
            for (String id : alternatives) {
                Integer d = depth.get(id);
                if (d != null && (best < 0 || d < best)) {
                    best = d;
                }
            }
            if (best < 0) {
                return -1;
            }
            max = Math.max(max, best);
        }
        return max + 1;
    }

    /** Objets d'une table, tags développés et tables référencées suivies. */
    static Set<String> drops(ContentSnapshot s, Map<String, LootSource> tables, LootSource first) {
        Set<String> out = new LinkedHashSet<>();
        Set<String> seen = new HashSet<>();
        List<LootSource> todo = new ArrayList<>();
        todo.add(first);
        seen.add(first.table());
        while (!todo.isEmpty()) {
            LootSource l = todo.remove(todo.size() - 1);
            out.addAll(l.items());
            l.tags().forEach(t -> out.addAll(s.itemTags().getOrDefault(t, Set.of())));
            for (String ref : l.tables()) {
                LootSource next = tables.get(ref);
                if (next != null && seen.add(ref)) {
                    todo.add(next);
                }
            }
        }
        return out;
    }

    private static Set<String> naturalBlocks(ContentSnapshot s, FilterConfig cfg) {
        Set<String> natural = new LinkedHashSet<>();
        s.world().dimensions().forEach((dim, info) -> {
            if (cfg.allowedDimensions().contains(dim)) {
                natural.addAll(info.naturalBlocks());
            }
        });
        natural.addAll(cfg.naturalBlocks());
        for (String tag : cfg.naturalBlockTags()) {
            natural.addAll(s.blockTags().getOrDefault(tag, Set.of()));
            Set<String> items = s.itemTags().getOrDefault(tag, Set.of());
            s.blockItem().forEach((block, item) -> {
                if (items.contains(item)) {
                    natural.add(block);
                }
            });
        }
        return natural;
    }
}
