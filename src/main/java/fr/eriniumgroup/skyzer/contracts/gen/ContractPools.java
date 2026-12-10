package fr.eriniumgroup.skyzer.contracts.gen;

import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;

import java.util.List;
import java.util.Map;

/** Pools prêts au tirage. */
public record ContractPools(List<PoolTarget> items, List<PoolTarget> entities, List<PoolTarget> bosses,
                            List<PoolTarget> biomes, List<PoolTarget> dimensions, List<PoolTarget> structures,
                            Map<SkyzerOrder, List<PoolTarget>> itemsByOrder, PoolReport report, long builtAtMs,
                            long buildMillis) {

    public static final ContractPools EMPTY = new ContractPools(List.of(), List.of(), List.of(), List.of(), List.of(),
            List.of(), Map.of(), new PoolReport(Map.of(), List.of(), List.of()), 0, 0);
}
