package fr.eriniumgroup.skyzer.contracts.model;

import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;

/** Un Contrat tiré, avant ses récompenses. */
public record ContractDraft(SkyzerOrder order, ContractPeriod period, ContractType type, TargetKind kind, String target,
                            long required, Difficulty difficulty, boolean boss, int act) {}
