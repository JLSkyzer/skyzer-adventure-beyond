package fr.eriniumgroup.skyzer.contracts.draw;

import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import fr.eriniumgroup.skyzer.contracts.model.ContractType;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;

import java.util.Map;
import java.util.Set;

public record DrawRequest(SkyzerOrder order, ContractPeriod period, int act, Set<String> excludeTargets,
                          double bossChance, Map<ContractType, Integer> typeWeights) {}
