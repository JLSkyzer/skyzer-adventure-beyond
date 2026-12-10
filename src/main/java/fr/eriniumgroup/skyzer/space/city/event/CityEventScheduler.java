package fr.eriniumgroup.skyzer.space.city.event;

import java.util.function.LongBinaryOperator;

/** Dates des événements de la Cité (fonctions pures). */
public final class CityEventScheduler {

    private CityEventScheduler() {}

    /** @param random tire entre ses deux bornes incluses */
    public static long next(long now, long min, long max, LongBinaryOperator random) {
        long low = Math.max(1, Math.min(min, max));
        long high = Math.max(low, Math.max(min, max));
        return now + random.applyAsLong(low, high);
    }

    public static boolean shouldStart(long now, long next, int players, boolean enabled) {
        return enabled && next > 0 && now >= next && players > 0;
    }

    public static long postpone(long now) {
        return now + 1200;
    }
}
