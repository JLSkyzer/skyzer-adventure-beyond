package fr.eriniumgroup.skyzer.space.equipment;

/** Règles de mouvement (parachute, propulseur, combinaison de Fusion), sans aucun type de Minecraft. */
public final class MobilityRules {

    private MobilityRules() {}

    public static boolean parachuteDeploys(boolean module, boolean onGround, float fallDistance, double vy, double deployFall) {
        return module && !onGround && fallDistance >= deployFall && vy < 0;
    }

    public static double clampFall(double vy, double maxFall) {
        return Math.max(vy, -maxFall);
    }

    public static boolean canThrust(long energy, int perTick) {
        return energy >= perTick;
    }

    public static boolean combatLocked(long now, long lastPvpTick, int lockTicks, boolean mobilityInPvp) {
        return !mobilityInPvp && now - lastPvpTick >= 0 && now - lastPvpTick < lockTicks;
    }

    public static boolean canBoost(long now, long lastBoost, int cooldown, int usedThisAir, int maxPerAir, boolean locked) {
        // lastBoost dans le futur (temps de jeu remis en arrière) : on n'attend pas indéfiniment
        return !locked && (now - lastBoost >= cooldown || now < lastBoost) && usedThisAir < maxPerAir;
    }

    public static double[] capHorizontal(double vx, double vz, double max) {
        double n = Math.hypot(vx, vz);
        return n <= max || n == 0 ? new double[] {vx, vz} : new double[] {vx * max / n, vz * max / n};
    }
}
