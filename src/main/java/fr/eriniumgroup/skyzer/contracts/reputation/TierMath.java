package fr.eriniumgroup.skyzer.contracts.reputation;

import java.util.List;
import java.util.OptionalLong;

/** Calculs de paliers. Le palier de départ (0) n'est pas un seuil à franchir. */
public final class TierMath {

    private TierMath() {}

    public static long[] thresholdsOf(List<Long> mins) {
        if (mins.isEmpty() || mins.get(0) != 0) {
            throw new IllegalArgumentException("le premier palier doit commencer à 0");
        }
        long[] out = new long[mins.size() - 1];
        long prev = 0;
        for (int i = 1; i < mins.size(); i++) {
            if (mins.get(i) <= prev) {
                throw new IllegalArgumentException("paliers strictement croissants attendus");
            }
            prev = mins.get(i);
            out[i - 1] = prev;
        }
        return out;
    }

    public static OptionalLong nextThreshold(long reputation, long[] thresholds) {
        for (long t : thresholds) {
            if (t > reputation) {
                return OptionalLong.of(t);
            }
        }
        return OptionalLong.empty();
    }
}
