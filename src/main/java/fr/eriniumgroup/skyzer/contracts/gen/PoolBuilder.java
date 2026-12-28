package fr.eriniumgroup.skyzer.contracts.gen;

import fr.eriniumgroup.skyzer.contracts.draw.DifficultyScale;
import fr.eriniumgroup.skyzer.contracts.model.Difficulty;
import fr.eriniumgroup.skyzer.contracts.model.HarvestWay;
import fr.eriniumgroup.skyzer.contracts.model.TargetKind;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/** Construit les pools à partir de la photographie du contenu : filtre, solveurs, Acte et difficulté. */
public final class PoolBuilder {

    private static final String OVERWORLD = "minecraft:overworld";

    private PoolBuilder() {}

    public static ContractPools build(ContentSnapshot s, FilterConfig cfg, DifficultyConfig diff) {
        long start = System.nanoTime();
        ContractFilter filter = new ContractFilter(cfg);
        ObtainabilitySolver.Obtainability obtain = ObtainabilitySolver.solve(s, cfg, Set.of(), diff.origins(), diff);
        FindabilitySolver.Findability find = FindabilitySolver.solve(s, cfg, obtain.depth()::containsKey);
        WorldActs.Acts worldActs = WorldActs.solve(s, cfg);
        Map<String, Set<HarvestWay>> harvest = HarvestSources.solve(s, obtain.depth().keySet(), find.entities());
        List<Exclusion> exclusions = new ArrayList<>();
        List<String> boosted = new ArrayList<>();

        Map<String, String> why = new HashMap<>();
        Map<String, List<String>> where = new HashMap<>();
        Map<String, Exclusion> byBlock = new HashMap<>();
        s.blockItem().forEach((block, item) -> {
            if (cfg.blacklistBlocks().contains(block)) {
                filter.checkBlock(block).ifPresent(x -> byBlock.put(item, new Exclusion(item, x.reason(), "block " + block)));
            }
        });

        List<PoolTarget> items = new ArrayList<>();
        for (var e : new TreeMap<>(s.items()).entrySet()) {
            String id = e.getKey();
            var excluded = filter.checkItem(id, e.getValue()).or(() -> Optional.ofNullable(byBlock.get(id)));
            if (excluded.isPresent()) {
                exclusions.add(excluded.get());
                continue;
            }
            Integer raw = obtain.depth().get(id);
            if (raw == null) {
                exclusions.add(new Exclusion(id, obtain.brokenOnly().contains(id) ? ExclusionReason.BROKEN_RECIPE_ONLY
                        : ExclusionReason.NOT_OBTAINABLE, ""));
                continue;
            }
            int depth = DifficultyScale.effectiveDepth(diff, raw, e.getValue().rarity(), obtain.lootOnly().contains(id));
            if (depth != raw) {
                boosted.add(id + " depth=" + raw + "+" + (depth - raw));
            }
            Set<HarvestWay> ways = harvest.getOrDefault(id, Set.of());
            items.add(new PoolTarget(TargetKind.ITEM, id, Math.max(modAct(cfg, id), worldActs.item(id)),
                    DifficultyScale.ofDepth(depth), depth, false, namespace(id), Set.copyOf(ways), false));
            why.put(id, "depth=" + raw + (depth != raw ? "+" + (depth - raw) : "") + " from="
                    + obtain.origin().getOrDefault(id, "?") + " rarity=" + e.getValue().rarity()
                    + " ways=" + HarvestWay.encode(ways));
        }

        List<PoolTarget> entities = new ArrayList<>();
        List<PoolTarget> bosses = new ArrayList<>();
        for (String id : sorted(find.entities())) {
            WorldInfo.EntityInfo info = s.world().entities().get(id);
            boolean boss = find.bosses().contains(id);
            if (!boss && !"MONSTER".equals(info.category())) {
                continue;
            }
            var excluded = filter.checkEntity(id, info.tags());
            if (excluded.isPresent()) {
                exclusions.add(excluded.get());
                continue;
            }
            if (!boss && info.health() > diff.huntMaxHealth()) {
                exclusions.add(new Exclusion(id, ExclusionReason.TOO_STRONG, "health=" + (long) info.health()));
                continue;
            }
            (boss ? bosses : entities).add(new PoolTarget(TargetKind.ENTITY, id,
                    Math.max(modAct(cfg, id), worldActs.entity(id)),
                    boss ? Difficulty.HARD : DifficultyScale.ofMonster(diff, info.health(), info.share()), 0, boss,
                    namespace(id)));
            why.put(id, "health=" + (long) info.health() + " share=" + percent(info.share()));
        }

        // l'Acte d'un biome ou d'une structure suit aussi sa dimension : la plus basse l'emporte
        Map<String, Integer> biomeDimAct = new LinkedHashMap<>();
        Map<String, Integer> structureDimAct = new LinkedHashMap<>();
        Map<String, Boolean> biomeOverworld = new LinkedHashMap<>();
        for (String dim : find.dimensions()) {
            int act = cfg.dimensionActs().getOrDefault(dim, 1);
            WorldInfo.DimensionInfo info = s.world().dimensions().get(dim);
            for (String b : info.biomes()) {
                biomeDimAct.merge(b, act, Math::min);
                biomeOverworld.merge(b, OVERWORLD.equals(dim), Boolean::logicalOr);
            }
            info.structureSets().values().forEach(set -> set.forEach(st -> structureDimAct.merge(st, act, Math::min)));
            Set<String> here = new LinkedHashSet<>(info.biomes());
            info.biomes().forEach(b -> here.addAll(s.world().biomeSpawns().getOrDefault(b, Set.of())));
            info.structureSets().values().forEach(set -> set.forEach(st -> {
                here.add(st);
                here.addAll(s.world().structureSpawns().getOrDefault(st, Set.of()));
            }));
            here.forEach(id -> where.computeIfAbsent(id, k -> new ArrayList<>()).add(dim));
        }

        List<PoolTarget> biomes = new ArrayList<>();
        for (String id : sorted(find.biomes())) {
            var excluded = filter.checkBiome(id);
            if (excluded.isPresent()) {
                exclusions.add(excluded.get());
                continue;
            }
            double share = s.world().biomeShare(id);
            boolean rare = share < diff.biomeRareShare();
            Difficulty level = rare ? Difficulty.HARD : share >= diff.biomeCommonShare()
                    && biomeOverworld.getOrDefault(id, false) ? Difficulty.EASY : Difficulty.MEDIUM;
            biomes.add(new PoolTarget(TargetKind.BIOME, id, Math.max(modAct(cfg, id), biomeDimAct.getOrDefault(id, 1)),
                    level, 0, false, namespace(id), Set.of(), rare));
            why.put(id, "share=" + percent(share) + (rare ? " weekly only" : ""));
        }
        List<PoolTarget> structures = new ArrayList<>();
        for (String id : sorted(find.structures())) {
            var excluded = filter.checkStructure(id);
            if (excluded.isPresent()) {
                exclusions.add(excluded.get());
                continue;
            }
            structures.add(new PoolTarget(TargetKind.STRUCTURE, id,
                    Math.max(modAct(cfg, id), structureDimAct.getOrDefault(id, 1)), Difficulty.MEDIUM, 0, false,
                    namespace(id)));
        }
        List<PoolTarget> dimensions = new ArrayList<>();
        for (String id : sorted(find.dimensions())) {
            // « aller dans l'Overworld » serait rempli d'avance : jamais proposé
            if (!OVERWORLD.equals(id)) {
                dimensions.add(new PoolTarget(TargetKind.DIMENSION, id, cfg.dimensionActs().getOrDefault(id, 1),
                        Difficulty.MEDIUM, 0, false, namespace(id)));
            }
        }
        find.excluded().forEach((id, reason) -> exclusions.add(new Exclusion(id, reason, "")));

        Map<SkyzerOrder, List<PoolTarget>> byOrder = new EnumMap<>(SkyzerOrder.class);
        for (SkyzerOrder order : SkyzerOrder.values()) {
            Set<String> mods = cfg.orderMods().getOrDefault(order, Set.of());
            byOrder.put(order, mods.isEmpty() ? List.copyOf(items) : items.stream()
                    .filter(t -> mods.contains(t.namespace()) || "minecraft".equals(t.namespace())).toList());
        }

        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("items", items.size());
        counts.put("harvestable", (int) items.stream().filter(PoolTarget::harvestable).count());
        counts.put("entities", entities.size());
        counts.put("bosses", bosses.size());
        counts.put("biomes", biomes.size());
        counts.put("structures", structures.size());
        counts.put("dimensions", dimensions.size());
        exclusions.sort(Comparator.comparing(Exclusion::id).thenComparing(x -> x.reason().name()));
        return new ContractPools(List.copyOf(items), List.copyOf(entities), List.copyOf(bosses), List.copyOf(biomes),
                List.copyOf(dimensions), List.copyOf(structures), byOrder,
                new PoolReport(counts, List.copyOf(exclusions), List.copyOf(boosted)), System.currentTimeMillis(),
                (System.nanoTime() - start) / 1_000_000, where, why);
    }

    private static String percent(double share) {
        return String.format(Locale.ROOT, "%.2f%%", share * 100);
    }

    private static List<String> sorted(Set<String> ids) {
        return ids.stream().sorted().toList();
    }

    private static String namespace(String id) {
        int colon = id.indexOf(':');
        return colon < 0 ? "minecraft" : id.substring(0, colon);
    }

    private static int modAct(FilterConfig cfg, String id) {
        return cfg.modActs().getOrDefault(namespace(id), cfg.defaultAct());
    }
}
