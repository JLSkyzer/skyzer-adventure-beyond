package fr.eriniumgroup.skyzer.world.miniboss;

/** Conditions d'apparition (pures). */
public final class MiniBossRules {

    /** Deux mini-boss ne s'éveillent pas à moins de cette distance. */
    public static final double MIN_SPACING = 256;

    private MiniBossRules() {}

    public static boolean eligible(boolean night, boolean biomeOk, boolean protectedZone, double distFromSpawn,
                                   double minDistFromSpawn, int activeCount, int maxActive, long ticksSincePlayerSpawn,
                                   long cooldown, double nearestOtherBoss) {
        return night && biomeOk && !protectedZone && distFromSpawn >= minDistFromSpawn && activeCount < maxActive
                && ticksSincePlayerSpawn >= cooldown && nearestOtherBoss >= MIN_SPACING;
    }
}
