package fr.eriniumgroup.skyzer.messenger.flight;

/**
 * Proximité d'une jambe de vol et d'un point, dans une dimension donnée. Logique pure (sans type Minecraft) : sert à
 * décider quels joueurs reçoivent la trajectoire d'un Messager. Une jambe inter-dimension se compose de deux
 * segments, un par dimension, aux mêmes formules que {@link FlightMath#position}.
 */
public final class TrackGeometry {

    private TrackGeometry() {}

    /** Vrai si la jambe passe à au plus {@code radius} blocs du point {@code (x, y, z)} de la dimension {@code dim}. */
    public static boolean near(Leg leg, String dim, double x, double y, double z, double radius) {
        Waypoint from = leg.from();
        Waypoint to = leg.to();
        if (!leg.interDim()) {
            return from.dim().equals(dim) && segmentDistance(from.x(), from.y(), from.z(), to.x(), to.y(), to.z(), x, y, z) <= radius;
        }
        double yMid = (from.y() + to.y()) / 2.0;
        if (from.dim().equals(dim)) {
            double k = leg.toScale() / leg.fromScale();
            double mx = (from.x() + to.x() * k) / 2.0;
            double mz = (from.z() + to.z() * k) / 2.0;
            if (segmentDistance(from.x(), from.y(), from.z(), mx, yMid, mz, x, y, z) <= radius) {
                return true;
            }
        }
        if (to.dim().equals(dim)) {
            double k = leg.fromScale() / leg.toScale();
            double mx = (from.x() * k + to.x()) / 2.0;
            double mz = (from.z() * k + to.z()) / 2.0;
            return segmentDistance(mx, yMid, mz, to.x(), to.y(), to.z(), x, y, z) <= radius;
        }
        return false;
    }

    /** Distance d'un point à un segment, en 3D. */
    static double segmentDistance(double ax, double ay, double az, double bx, double by, double bz,
                                  double px, double py, double pz) {
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        double len2 = dx * dx + dy * dy + dz * dz;
        double t = len2 == 0 ? 0 : ((px - ax) * dx + (py - ay) * dy + (pz - az) * dz) / len2;
        t = Math.max(0.0, Math.min(1.0, t));
        double cx = ax + dx * t - px;
        double cy = ay + dy * t - py;
        double cz = az + dz * t - pz;
        return Math.sqrt(cx * cx + cy * cy + cz * cz);
    }
}
