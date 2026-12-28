package fr.eriniumgroup.skyzer.contracts.draw;

import fr.eriniumgroup.skyzer.contracts.gen.ContractPools;
import fr.eriniumgroup.skyzer.contracts.gen.DifficultyConfig;
import fr.eriniumgroup.skyzer.contracts.gen.PoolTarget;
import fr.eriniumgroup.skyzer.contracts.model.ContractDraft;
import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import fr.eriniumgroup.skyzer.contracts.model.ContractType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;

/** Tirage d'un Contrat : un type selon les poids de l'Ordre, puis une cible permise à l'Acte du joueur. */
public final class ContractDrawer {

    private ContractDrawer() {}

    public static Optional<ContractDraft> draw(ContractPools pools, DifficultyConfig diff, DrawRequest req,
                                               RandomGenerator rng) {
        List<PoolTarget> items = allowed(pools.itemsByOrder().getOrDefault(req.order(), List.of()), req);
        List<PoolTarget> harvest = items.stream().filter(PoolTarget::harvestable).toList();
        List<PoolTarget> mobs = allowed(pools.entities(), req);
        List<PoolTarget> bosses = req.period() == ContractPeriod.WEEKLY ? allowed(pools.bosses(), req) : List.of();
        List<List<PoolTarget>> places = new ArrayList<>();
        for (List<PoolTarget> list : List.of(pools.biomes(), pools.structures(), pools.dimensions())) {
            List<PoolTarget> ok = allowed(list, req);
            if (!ok.isEmpty()) {
                places.add(ok);
            }
        }

        Map<ContractType, Integer> weights = new EnumMap<>(ContractType.class);
        for (ContractType t : ContractType.values()) {
            boolean empty = switch (t) {
                case HARVEST -> harvest.isEmpty();
                case DELIVERY -> items.isEmpty();
                case HUNT -> mobs.isEmpty() && bosses.isEmpty();
                case EXPLORE -> places.isEmpty();
            };
            int w = req.typeWeights().getOrDefault(t, 0);
            if (!empty && w > 0) {
                weights.put(t, w);
            }
        }
        long total = weights.values().stream().mapToLong(Integer::longValue).sum();
        if (total <= 0) {
            return Optional.empty();
        }
        long pick = rng.nextLong(total);
        ContractType type = null;
        for (var e : weights.entrySet()) {
            pick -= e.getValue();
            if (pick < 0) {
                type = e.getKey();
                break;
            }
        }
        PoolTarget target = switch (type) {
            case HARVEST -> any(harvest, rng);
            case DELIVERY -> any(items, rng);
            case HUNT -> {
                boolean boss = !bosses.isEmpty() && (mobs.isEmpty() || rng.nextDouble() < req.bossChance());
                yield any(boss ? bosses : mobs, rng);
            }
            case EXPLORE -> any(places.get(rng.nextInt(places.size())), rng);
        };
        return Optional.of(new ContractDraft(req.order(), req.period(), type, target.kind(), target.id(),
                DifficultyScale.quantity(diff, target, type, req.period()), target.difficulty(), target.boss(),
                target.act(), type == ContractType.HARVEST ? target.ways() : Set.of()));
    }

    private static List<PoolTarget> allowed(List<PoolTarget> pool, DrawRequest req) {
        List<PoolTarget> out = new ArrayList<>();
        for (PoolTarget t : pool) {
            if (t.act() <= req.act() && (!t.weeklyOnly() || req.period() == ContractPeriod.WEEKLY)
                    && !req.excludeTargets().contains(t.id())) {
                out.add(t);
            }
        }
        return out;
    }

    private static PoolTarget any(List<PoolTarget> list, RandomGenerator rng) {
        return list.get(rng.nextInt(list.size()));
    }
}
