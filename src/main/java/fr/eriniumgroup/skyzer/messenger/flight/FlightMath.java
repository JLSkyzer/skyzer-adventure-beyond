package fr.eriniumgroup.skyzer.messenger.flight;

/**
 * Mathématiques de vol des Messagers : durée, position, restant, frais. Logique pure, sans type Minecraft.
 *
 * <p>Base de temps : les ticks de jeu ({@code server.overworld().getGameTime()}), qui ne courent pas serveur éteint.
 * Un vol est donc <b>figé pendant un arrêt</b> : résultat déterministe, un arrêt de maintenance ne livre pas tout
 * d'un coup (décision 2 du plan M4).
 */
public final class FlightMath {

    private FlightMath() {}

    /**
     * Distance d'un vol. Même dimension : distance 3D. Sinon : distance <b>horizontale</b> entre {@code a} ramené à
     * l'échelle de {@code b} (comme un portail du Nether) et {@code b}.
     */
    public static double distance(Waypoint a, double scaleA, Waypoint b, double scaleB) {
        if (a.dim().equals(b.dim())) {
            double dx = a.x() - b.x();
            double dy = a.y() - b.y();
            double dz = a.z() - b.z();
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
        double dx = a.x() * scaleA / scaleB - b.x();
        double dz = a.z() * scaleA / scaleB - b.z();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Durée d'une jambe : au moins une seconde, plafonnée, plus le supplément inter-dimension (hors plafond). */
    public static long legTicks(double distance, double speedBlocksPerSecond, long maxLegTicks, long extraTicks) {
        long raw = (long) Math.ceil(distance * 20.0 / speedBlocksPerSecond);
        return Math.max(20, Math.min(raw, maxLegTicks)) + extraTicks;
    }

    /** Avancement de la jambe, de 0 à 1 ({@code now} fractionnaire : le rendu client interpole entre deux ticks). */
    public static double progress(Leg leg, double now) {
        if (leg.durationTicks() <= 0) return 1.0;
        double p = (now - leg.startTick()) / (double) leg.durationTicks();
        return Math.max(0.0, Math.min(1.0, p));
    }

    /**
     * Position à l'instant {@code now}. Inter-dimension : avant la mi-parcours dans la dimension de départ
     * (arrivée ramenée à l'échelle de départ), après dans celle d'arrivée (départ ramené à l'échelle d'arrivée).
     * L'altitude reste celle de l'extrémité située dans la dimension courante : celle de l'autre dimension n'y a pas
     * de sens (un Comptoir à y=-60 ferait plonger sous terre un Messager parti du Nether).
     */
    public static Waypoint position(Leg leg, double now) {
        double p = progress(leg, now);
        Waypoint from = leg.from();
        Waypoint to = leg.to();
        if (!leg.interDim()) {
            if (p <= 0.0) return from;
            if (p >= 1.0) return to;
            return new Waypoint(from.dim(), lerp(from.x(), to.x(), p), lerp(from.y(), to.y(), p), lerp(from.z(), to.z(), p));
        }
        if (p < 0.5) {
            double k = leg.toScale() / leg.fromScale();
            double tx = to.x() * k;
            double tz = to.z() * k;
            return new Waypoint(from.dim(), lerp(from.x(), tx, p), from.y(), lerp(from.z(), tz, p));
        }
        double k = leg.fromScale() / leg.toScale();
        double fx = from.x() * k;
        double fz = from.z() * k;
        if (p >= 1.0) return to;
        return new Waypoint(to.dim(), lerp(fx, to.x(), p), to.y(), lerp(fz, to.z(), p));
    }

    private static double lerp(double a, double b, double p) {
        return a + (b - a) * p;
    }

    public static int progressPermille(Leg leg, long now) {
        return (int) Math.floor(progress(leg, now) * 1000.0);
    }

    public static double remainingDistance(Leg leg, long now) {
        return leg.distance() * (1.0 - progress(leg, now));
    }

    public static long remainingTicks(Leg leg, long now) {
        return Math.max(0, leg.endTick() - now);
    }

    /** Frais de port en centimes : fixe + distance par 100 blocs + supplément inter-dimension (calcul en {@code long}). */
    public static long shippingFee(double distance, long fixedCents, long centsPer100Blocks, long interDimCents) {
        return fixedCents + (long) Math.floor(distance) * centsPer100Blocks / 100 + interDimCents;
    }
}
