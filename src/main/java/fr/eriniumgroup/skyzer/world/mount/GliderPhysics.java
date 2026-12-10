package fr.eriniumgroup.skyzer.world.mount;

/** Vol du Planeur (pur). Vitesses en blocs par tick. */
public final class GliderPhysics {

    /** Gravité appliquée en vol. */
    public static final double GRAVITY = 0.08;
    /**
     * Chute minimale : au-dessus de -0,03125 par tick, le serveur vanilla compte un véhicule comme flottant et expulse
     * son pilote quand le vol est interdit.
     */
    public static final double MIN_SINK = 0.04;
    /** Inclinaison (degrés vers le bas) à partir de laquelle on plonge. */
    private static final double DIVE_PITCH = 30;

    private GliderPhysics() {}

    public static double nextVerticalSpeed(double vy, double gravity, double sinkRate) {
        return Math.max(vy - gravity, -sinkRate);
    }

    /** Vitesse verticale du tick : plané, ou plongée quand le pilote regarde vers le bas. */
    public static double verticalSpeed(double vy, double pitch, double glideSpeed, double sinkRate) {
        if (pitch > DIVE_PITCH) {
            return -glideSpeed * Math.sin(Math.toRadians(Math.min(90, pitch)));
        }
        return nextVerticalSpeed(vy, GRAVITY, Math.max(MIN_SINK, sinkRate));
    }

    /** Élan d'un battement selon la charge du saut (0 à 100). */
    public static double flapImpulse(int jumpPower) {
        return 0.4 + 0.6 * Math.max(0, Math.min(100, jumpPower)) / 100.0;
    }

    /** Distance parcourue en planant depuis {@code height} blocs. */
    public static double glideDistance(double height, double glideSpeed, double gravity, double sinkRate) {
        double y = height;
        double vy = 0;
        double distance = 0;
        for (int tick = 0; tick < 100_000 && y > 0; tick++) {
            vy = nextVerticalSpeed(vy, gravity, sinkRate);
            y += vy;
            distance += glideSpeed;
        }
        return distance;
    }
}
