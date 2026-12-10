package fr.eriniumgroup.skyzer.world.fauna;

/** Règles d'apparition pures. */
public final class FaunaSpawnRules {

    private FaunaSpawnRules() {}

    public static boolean passesChance(double chance, double roll) {
        return roll < chance;
    }

    public static boolean isNightTime(long dayTime) {
        long t = Math.floorMod(dayTime, 24_000L);
        return t >= 13_000 && t < 23_000;
    }

    /** Sous terre : à {@code maxY} ou plus bas, et sans ciel. */
    public static boolean underground(int y, int maxY, boolean seesSky) {
        return y <= maxY && !seesSky;
    }
}
