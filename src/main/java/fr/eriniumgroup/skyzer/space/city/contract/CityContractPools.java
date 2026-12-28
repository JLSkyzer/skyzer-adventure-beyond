package fr.eriniumgroup.skyzer.space.city.contract;

import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import fr.eriniumgroup.skyzer.contracts.model.ContractType;
import fr.eriniumgroup.skyzer.contracts.model.Difficulty;
import fr.eriniumgroup.skyzer.contracts.model.TargetKind;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

/** Les cibles des Contrats de la lune et de la Cité (tirage uniforme sur l'union), sans état. */
public final class CityContractPools {

    public record Target(ContractType type, TargetKind kind, String id, long min, long max, Difficulty difficulty,
                         boolean weeklyOnly, boolean boss) {}

    // minerai, givre et cristal se minent : casser un bloc ne compte pas comme récolte, ils se livrent donc
    public static final List<Target> MOON = List.of(
            item(ContractType.DELIVERY, "raw_fusionite", 12, 36, Difficulty.MEDIUM),
            item(ContractType.DELIVERY, "regolith_fleece", 8, 24, Difficulty.EASY),
            item(ContractType.DELIVERY, "umbral_essence", 2, 6, Difficulty.HARD),
            new Target(ContractType.DELIVERY, TargetKind.ITEM, "skyzer_beyond:fusionite_meteorite", 3, 3,
                    Difficulty.HARD, true, false),
            hunt("crater_skimmer", 5, 15, Difficulty.EASY),
            hunt("umbral_stalker", 3, 9, Difficulty.HARD));

    public static final List<Target> CITY = List.of(
            item(ContractType.DELIVERY, "eternal_frost_shard", 16, 48, Difficulty.MEDIUM),
            item(ContractType.DELIVERY, "memory_crystal", 4, 12, Difficulty.HARD),
            item(ContractType.DELIVERY, "crystal_fern", 16, 48, Difficulty.EASY),
            hunt("elite_sentinel", 5, 15, Difficulty.MEDIUM),
            hunt("void_ray", 3, 9, Difficulty.HARD),
            // les Échos ne sortent que pendant les tempêtes : une journée ne suffirait pas
            new Target(ContractType.HUNT, TargetKind.ENTITY, "skyzer_beyond:echo", 6, 18, Difficulty.MEDIUM, true, false),
            new Target(ContractType.HUNT, TargetKind.ENTITY, "skyzer_beyond:frost_warden", 1, 1, Difficulty.HARD, true,
                    true));

    private CityContractPools() {}

    private static Target item(ContractType type, String name, long min, long max, Difficulty difficulty) {
        return new Target(type, TargetKind.ITEM, "skyzer_beyond:" + name, min, max, difficulty, false, false);
    }

    private static Target hunt(String name, long min, long max, Difficulty difficulty) {
        return new Target(ContractType.HUNT, TargetKind.ENTITY, "skyzer_beyond:" + name, min, max, difficulty, false,
                false);
    }

    /** Une cible tirée parmi celles de la période, jamais une exclue ; {@code null} si tout est exclu. */
    @Nullable
    public static Target draw(ContractPeriod period, Set<String> exclude, RandomGenerator random) {
        List<Target> pool = new ArrayList<>();
        for (List<Target> list : List.of(MOON, CITY)) {
            for (Target t : list) {
                if ((period == ContractPeriod.WEEKLY || !t.weeklyOnly()) && !exclude.contains(t.id())) {
                    pool.add(t);
                }
            }
        }
        return pool.isEmpty() ? null : pool.get(random.nextInt(pool.size()));
    }

    public static long amount(Target t, RandomGenerator random) {
        return t.min() == t.max() ? t.min() : t.min() + random.nextLong(t.max() - t.min() + 1);
    }
}
