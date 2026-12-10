package fr.eriniumgroup.skyzer.space.city.quarter;

import java.util.Set;

/** Règles pures des défis. */
public final class QuarterRules {

    private QuarterRules() {}

    public static boolean available(long now, long lastSuccess, long cooldownMs, boolean resonanceBonusUnused) {
        return resonanceBonusUnused || lastSuccess == 0 || now - lastSuccess >= cooldownMs;
    }

    /** Minutes restantes, arrondies au-dessus. */
    public static long minutesLeft(long now, long lastSuccess, long cooldownMs) {
        return Math.max(0, (lastSuccess + cooldownMs - now + 59_999) / 60_000);
    }

    public static boolean bossUnlocked(Set<Quarter> done, boolean requireQuarters) {
        return !requireQuarters || done.containsAll(Set.of(Quarter.MARKET, Quarter.WORKSHOP, Quarter.OBSERVATORY,
                Quarter.GARDENS));
    }

    /** Taille de chaque vague de l'Atelier. */
    public static int[] waves(int first, int step, int count) {
        int[] out = new int[count];
        for (int i = 0; i < count; i++) {
            out[i] = first + step * i;
        }
        return out;
    }
}
