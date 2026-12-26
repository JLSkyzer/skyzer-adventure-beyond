package fr.eriniumgroup.skyzer.economy;

import java.util.Optional;

/** Coupures : décomposition gloutonne, valable seulement sur un système canonique (vérifié par {@link #validate}). */
public final class CurrencyMath {

    public static final long[] DEFAULT_VALUES = {10, 50, 100, 500, 1_000, 5_000, 10_000, 50_000, 100_000};

    private CurrencyMath() {}

    /** Nombre de chaque coupure (même ordre que {@code values}), ou {@code null} si un reste subsiste. */
    public static long[] greedy(long cents, long[] values) {
        long[] out = new long[values.length];
        long rest = cents;
        for (int i = values.length - 1; i >= 0; i--) {
            out[i] = rest / values[i];
            rest %= values[i];
        }
        return rest == 0 ? out : null;
    }

    public static boolean isCanonical(long[] values) {
        int n = values.length;
        if (n < 2) {
            return true;
        }
        int limit = (int) (values[n - 1] + values[n - 2]);
        int[] min = new int[limit + 1];
        for (int m = 1; m <= limit; m++) {
            int best = Integer.MAX_VALUE;
            for (long v : values) {
                if (v <= m && min[(int) (m - v)] != Integer.MAX_VALUE) {
                    best = Math.min(best, min[(int) (m - v)] + 1);
                }
            }
            min[m] = best;
        }
        for (int m = 1; m <= limit; m++) {
            long[] g = greedy(m, values);
            if (g == null) {
                if (min[m] != Integer.MAX_VALUE) {
                    return false;
                }
                continue;
            }
            long count = 0;
            for (long c : g) {
                count += c;
            }
            if (count != min[m]) {
                return false;
            }
        }
        return true;
    }

    public static Optional<String> validate(long[] values) {
        if (values.length == 0) {
            return Optional.of("no denomination");
        }
        for (int i = 0; i < values.length; i++) {
            if (values[i] <= 0) {
                return Optional.of("zero or negative value: " + values[i]);
            }
            if (i > 0 && values[i] <= values[i - 1]) {
                return Optional.of("duplicate values or values not in increasing order: " + values[i - 1] + ", " + values[i]);
            }
        }
        return isCanonical(values) ? Optional.empty() : Optional.of("non-canonical system: the greedy algorithm would not always give the fewest coins");
    }
}
