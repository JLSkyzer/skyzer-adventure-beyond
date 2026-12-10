package fr.eriniumgroup.skyzer.contracts.category;

import fr.eriniumgroup.skyzer.contracts.gen.ContractPools;
import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;

import java.util.Set;
import java.util.UUID;
import java.util.random.RandomGenerator;

public record DrawContext(UUID player, int act, ContractPeriod period, SkyzerOrder order, Set<String> excludeTargets,
                          RandomGenerator random, ContractPools pools) {}
