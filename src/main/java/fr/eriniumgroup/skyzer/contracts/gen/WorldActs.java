package fr.eriniumgroup.skyzer.contracts.gen;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Acte imposé par le monde aux objets et aux mobs : le plus petit Acte dont les seules dimensions permettent déjà de
 * les obtenir ou de les trouver (blocs naturels, mobs, boss de {@code boss_dimensions}, invocations).
 */
final class WorldActs {

    private static final int LAST = 3;

    record Acts(Map<String, Integer> items, Map<String, Integer> entities) {

        int item(String id) {
            return items.getOrDefault(id, LAST);
        }

        int entity(String id) {
            return entities.getOrDefault(id, LAST);
        }
    }

    private WorldActs() {}

    static Acts solve(ContentSnapshot s, FilterConfig cfg) {
        Map<String, Integer> items = new HashMap<>();
        Map<String, Integer> entities = new HashMap<>();
        for (int act = 1; act < LAST; act++) {
            Set<String> open = new LinkedHashSet<>();
            Set<String> closed = new LinkedHashSet<>();
            for (String dim : cfg.allowedDimensions()) {
                (cfg.dimensionActs().getOrDefault(dim, 1) <= act ? open : closed).add(dim);
            }
            // ce que seules les dimensions encore fermées font apparaître ne compte pas, même listé ailleurs
            Set<String> lockedBlocks = blocks(s, closed);
            lockedBlocks.removeAll(blocks(s, open));
            Set<String> lockedMobs = mobs(s, closed);
            lockedMobs.removeAll(mobs(s, open));
            Set<String> spawners = new LinkedHashSet<>(cfg.spawnerEntities());
            spawners.removeAll(lockedMobs);
            Set<String> extra = new LinkedHashSet<>(cfg.extraFindableEntities());
            extra.removeAll(lockedMobs);

            FilterConfig reduced = cfg.restricted(open, spawners, extra);
            var obtain = ObtainabilitySolver.solve(without(s, closed, act), reduced, lockedBlocks, Origins.NONE,
                    null);
            var find = FindabilitySolver.solve(s, reduced, obtain.depth()::containsKey);
            int current = act;
            obtain.depth().keySet().forEach(i -> items.putIfAbsent(i, current));
            find.entities().forEach(e -> entities.putIfAbsent(e, current));
        }
        return new Acts(items, entities);
    }

    /** Les coffres et le troc qui portent le nom d'une dimension encore fermée sont retirés. */
    private static ContentSnapshot without(ContentSnapshot s, Set<String> closed, int act) {
        boolean nether = closed.contains("minecraft:the_nether");
        boolean end = closed.contains("minecraft:the_end");
        var loot = s.loot().stream().filter(l -> {
            if (l.kind() == LootKind.BLOCK || l.kind() == LootKind.ENTITY) {
                return true;
            }
            String t = l.table();
            return !(nether && (t.contains("nether") || t.contains("bastion") || t.contains("piglin")))
                    && !(end && t.contains("end_city"));
        }).toList();
        return new ContentSnapshot(s.items(), s.itemTags(), s.fluidTags(), s.recipes(), loot, s.world(),
                s.tradeResults(), s.blockItem(), s.blockTags());
    }

    private static Set<String> blocks(ContentSnapshot s, Set<String> dimensions) {
        Set<String> out = new LinkedHashSet<>();
        dimensions.forEach(d -> {
            var info = s.world().dimensions().get(d);
            if (info != null) {
                out.addAll(info.naturalBlocks());
            }
        });
        return out;
    }

    private static Set<String> mobs(ContentSnapshot s, Set<String> dimensions) {
        Set<String> out = new LinkedHashSet<>();
        dimensions.forEach(d -> {
            var info = s.world().dimensions().get(d);
            if (info == null) {
                return;
            }
            info.biomes().forEach(b -> out.addAll(s.world().biomeSpawns().getOrDefault(b, Set.of())));
            info.structureSets().values().forEach(set -> set.forEach(
                    st -> out.addAll(s.world().structureSpawns().getOrDefault(st, Set.of()))));
        });
        return out;
    }
}
