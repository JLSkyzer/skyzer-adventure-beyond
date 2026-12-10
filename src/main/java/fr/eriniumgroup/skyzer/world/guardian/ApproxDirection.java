package fr.eriniumgroup.skyzer.world.guardian;

/** Direction et distance approximatives (rumeurs) : jamais de coordonnées exactes. Nord = -z. */
public final class ApproxDirection {

    private static final String[] WINDS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};

    private ApproxDirection() {}

    public static String eightWind(double dx, double dz) {
        double degrees = Math.toDegrees(Math.atan2(dx, -dz));
        int i = (int) Math.floorMod(Math.round(degrees / 45.0), 8L);
        return "skyzer_beyond.direction." + WINDS[i];
    }

    public static long roundDistance(double d, int step) {
        return Math.round(d / step) * step;
    }
}
