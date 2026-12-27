package fr.eriniumgroup.skyzer.warehouse.porter;

import java.util.List;

/**
 * Mouvement d'un robot : images clés datées, la même chose pour le serveur (qui décide) et le client (qui dessine).
 *
 * @param start instant de départ, en ticks
 */
public record Motion(long start, List<Frame> frames) {

    /**
     * @param tick instant d'arrivée, compté depuis {@code start}
     * @param ease manière d'y venir
     * @param rise sol le long du roulage, en demi-blocs au-dessus du départ, relevé tous les demi-blocs ; vide sur le plat
     */
    public record Frame(int tick, Pose pose, Ease ease, List<Integer> rise) {

        public Frame(int tick, Pose pose, Ease ease) {
            this(tick, pose, ease, List.of());
        }

        /** Hauteur du sol à cette distance du départ ; prolongé tout droit aux deux bouts. */
        private double ground(double s) {
            int i = Math.max(0, Math.min(rise.size() - 2, (int) Math.floor(s * 2)));
            return (rise.get(i) + (rise.get(i + 1) - rise.get(i)) * (s * 2 - i)) / 2;
        }
    }

    /** Vitesse de croisière (blocs/s) et accélération (blocs/s²) du roulage. */
    public static final double SPEED = 3.0, ACCEL = 4.0;
    /** Du centre du chariot à ses roues : il s'incline comme la droite qui les relie. */
    private static final double AXLE = 0.4;

    public Motion {
        frames = List.copyOf(frames);
    }

    public static Motion still(long now, Pose pose) {
        return new Motion(now, List.of(new Frame(0, pose, Ease.SMOOTH)));
    }

    public long end() {
        return start + frames.get(frames.size() - 1).tick();
    }

    public Pose last() {
        return frames.get(frames.size() - 1).pose();
    }

    public Pose at(double now) {
        double t = now - start;
        Frame a = frames.get(0);
        if (t <= a.tick()) {
            return a.pose();
        }
        for (int i = 1; i < frames.size(); i++) {
            Frame b = frames.get(i);
            if (t < b.tick()) {
                return between(a.pose(), b, (t - a.tick()) / (b.tick() - a.tick()));
            }
            a = b;
        }
        return a.pose();
    }

    /** Inclinaison du chariot, en degrés : positive quand il monte dans le sens où il roule. */
    public float climb(double now) {
        double t = now - start;
        Frame a = frames.get(0);
        for (int i = 1; i < frames.size() && t >= a.tick(); i++) {
            Frame b = frames.get(i);
            if (t < b.tick()) {
                if (b.rise().isEmpty()) {
                    return 0;
                }
                double d = distance(a.pose(), b.pose()), s = d * roll(d, (t - a.tick()) / (b.tick() - a.tick()));
                return (float) Math.toDegrees(Math.atan2(b.ground(s + AXLE) - b.ground(s - AXLE), 2 * AXLE));
            }
            a = b;
        }
        return 0;
    }

    private static double distance(Pose a, Pose b) {
        return Math.abs(b.x() - a.x()) + Math.abs(b.z() - a.z());
    }

    private static Pose between(Pose a, Frame to, double u) {
        Pose b = to.pose();
        double d = distance(a, b), k = to.ease() == Ease.ROLL ? roll(d, u) : u * u * (3 - 2 * u);
        float f = (float) k;
        double y = to.rise().isEmpty() ? (b.y() - a.y()) * k : (to.ground(d * k - AXLE) + to.ground(d * k + AXLE)) / 2;
        return new Pose(a.x() + (b.x() - a.x()) * k, a.y() + y, a.z() + (b.z() - a.z()) * k,
                a.yaw() + Pose.turnBetween(a.yaw(), b.yaw()) * f, a.mast() + (b.mast() - a.mast()) * f,
                a.armYaw() + Pose.turnBetween(a.armYaw(), b.armYaw()) * f, a.arm() + (b.arm() - a.arm()) * f);
    }

    /** Durée en secondes pour rouler {@code d} blocs, départ et arrivée à l'arrêt. */
    public static double rollSeconds(double d) {
        double ramp = SPEED * SPEED / ACCEL;
        return d >= ramp ? d / SPEED + SPEED / ACCEL : 2 * Math.sqrt(d / ACCEL);
    }

    /** Part de la distance parcourue à la part {@code u} de la durée. */
    static double roll(double d, double u) {
        if (d <= 0) {
            return u;
        }
        double total = rollSeconds(d), t = u * total;
        double ramp = Math.min(SPEED / ACCEL, total / 2);
        double done;
        if (t < ramp) {
            done = ACCEL * t * t / 2;
        } else if (t > total - ramp) {
            double left = total - t;
            done = d - ACCEL * left * left / 2;
        } else {
            done = ACCEL * ramp * ramp / 2 + SPEED * (t - ramp);
        }
        return done / d;
    }
}
