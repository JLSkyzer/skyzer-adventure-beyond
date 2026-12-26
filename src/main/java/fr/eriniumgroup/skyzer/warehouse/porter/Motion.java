package fr.eriniumgroup.skyzer.warehouse.porter;

import java.util.List;

/**
 * Mouvement d'un robot : images clés datées, la même chose pour le serveur (qui décide) et le client (qui dessine).
 *
 * @param start instant de départ, en ticks
 */
public record Motion(long start, List<Frame> frames) {

    /** @param tick instant d'arrivée, compté depuis {@code start} ; {@code ease} : manière d'y venir */
    public record Frame(int tick, Pose pose, Ease ease) {}

    /** Vitesse de croisière (blocs/s) et accélération (blocs/s²) du roulage. */
    public static final double SPEED = 3.0, ACCEL = 4.0;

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
                return between(a.pose(), b.pose(), b.ease(), (t - a.tick()) / (b.tick() - a.tick()));
            }
            a = b;
        }
        return a.pose();
    }

    private static Pose between(Pose a, Pose b, Ease ease, double u) {
        double k = ease == Ease.ROLL ? roll(Math.abs(b.x() - a.x()) + Math.abs(b.z() - a.z()) + Math.abs(b.y() - a.y()), u) : u * u * (3 - 2 * u);
        float f = (float) k;
        return new Pose(a.x() + (b.x() - a.x()) * k, a.y() + (b.y() - a.y()) * k, a.z() + (b.z() - a.z()) * k,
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
