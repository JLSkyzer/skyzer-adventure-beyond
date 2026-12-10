package fr.eriniumgroup.skyzer.space.event;

import java.util.function.LongBinaryOperator;

/** Dates de la pluie de météores, sans type de Minecraft. */
public final class MeteorScheduler {

    private MeteorScheduler() {}

    /** @param uniform tirage uniforme dans [a, b]. */
    public static long nextStart(long now, long minInterval, long maxInterval, LongBinaryOperator uniform) {
        long max = Math.max(minInterval, maxInterval);
        return now + uniform.applyAsLong(minInterval, max);
    }

    public static boolean shouldStart(long now, long nextStart, int playersInDimension) {
        return now >= nextStart && playersInDimension > 0;
    }

    /** Personne sur la lune : on reporte d'une minute, sans rien cumuler. */
    public static long postpone(long now) {
        return now + 1200;
    }
}
