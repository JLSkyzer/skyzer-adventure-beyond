package fr.eriniumgroup.skyzer.contracts.model;

import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;

import java.util.Set;

/** Un Contrat tiré, avant ses récompenses. */
public record ContractDraft(SkyzerOrder order, ContractPeriod period, ContractType type, TargetKind kind, String target,
                            long required, Difficulty difficulty, boolean boss, int act, Set<HarvestWay> ways) {

    public ContractDraft(SkyzerOrder order, ContractPeriod period, ContractType type, TargetKind kind, String target,
                         long required, Difficulty difficulty, boolean boss, int act) {
        this(order, period, type, kind, target, required, difficulty, boss, act, Set.of());
    }

    public ContractDraft withRequired(long n) {
        return new ContractDraft(order, period, type, kind, target, n, difficulty, boss, act, ways);
    }
}
