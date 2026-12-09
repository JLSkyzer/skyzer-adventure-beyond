package fr.eriniumgroup.skyzer.core.progress;

import java.util.EnumMap;
import java.util.Map;

/** Paliers de réputation par Ordre ; M8 les remplit au chargement de sa configuration. */
public final class ReputationTiers {

    private static final Map<SkyzerOrder, long[]> TIERS = new EnumMap<>(SkyzerOrder.class);

    private ReputationTiers() {}

    public static synchronized void set(SkyzerOrder o, long[] thresholds) {
        long prev = -1;
        for (long t : thresholds) {
            if (t < 0 || t <= prev) {
                throw new IllegalArgumentException("seuils strictement croissants et >= 0 attendus");
            }
            prev = t;
        }
        TIERS.put(o, thresholds.clone());
    }

    public static synchronized long[] thresholds(SkyzerOrder o) {
        return TIERS.getOrDefault(o, new long[0]).clone();
    }

    /** Nombre de seuils inférieurs ou égaux à {@code value}. */
    public static int tierOf(long value, long[] thresholds) {
        int n = 0;
        for (long t : thresholds) {
            if (t <= value) {
                n++;
            }
        }
        return n;
    }
}
