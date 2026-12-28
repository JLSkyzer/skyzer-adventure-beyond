package fr.eriniumgroup.skyzer.contracts.gen;

import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;

import java.util.List;
import java.util.Map;

/**
 * Pools prêts au tirage. {@code where} : dimensions où se trouvent un mob, un biome ou une structure ;
 * {@code why} : ce qui a donné sa difficulté à chaque cible (commande du staff).
 */
public record ContractPools(List<PoolTarget> items, List<PoolTarget> entities, List<PoolTarget> bosses,
                            List<PoolTarget> biomes, List<PoolTarget> dimensions, List<PoolTarget> structures,
                            Map<SkyzerOrder, List<PoolTarget>> itemsByOrder, PoolReport report, long builtAtMs,
                            long buildMillis, Map<String, List<String>> where, Map<String, String> why) {

    /** Sans lieux ni explications (essais). */
    public ContractPools(List<PoolTarget> items, List<PoolTarget> entities, List<PoolTarget> bosses,
                         List<PoolTarget> biomes, List<PoolTarget> dimensions, List<PoolTarget> structures,
                         Map<SkyzerOrder, List<PoolTarget>> itemsByOrder, PoolReport report, long builtAtMs,
                         long buildMillis) {
        this(items, entities, bosses, biomes, dimensions, structures, itemsByOrder, report, builtAtMs, buildMillis,
                Map.of(), Map.of());
    }

    public static final ContractPools EMPTY = new ContractPools(List.of(), List.of(), List.of(), List.of(), List.of(),
            List.of(), Map.of(), new PoolReport(Map.of(), List.of(), List.of()), 0, 0);
}
