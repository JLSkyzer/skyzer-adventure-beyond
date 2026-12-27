package fr.eriniumgroup.skyzer.warehouse.porter;

import fr.eriniumgroup.skyzer.warehouse.rail.Cell;
import fr.eriniumgroup.skyzer.warehouse.rail.RailMap;

import java.util.ArrayList;
import java.util.List;

/**
 * Écrit les images clés d'un déplacement : bras replié, mât replié avant de rouler, arrêt complet avant de pivoter, puis
 * mât et tête vers le bloc visé, enfin le bras.
 */
public final class MotionPlanner {

    /** Secondes par bloc de monte-charge. */
    private static final double LIFT = 0.5;
    private static final double TURN = 0.6, MAST_PER_LEVEL = 0.5, MIN_MAST = 0.35, HEAD = 0.35, ARM = 0.5;

    /** Durée des gestes : 1 à pleine énergie sans amélioration, 4 sans courant. */
    private final double roll, arm;
    private final List<Motion.Frame> frames = new ArrayList<>();
    private Pose pose;
    private double seconds;

    public MotionPlanner(Pose from, double slow) {
        this(from, slow, slow);
    }

    /**
     * @param roll multiplie la durée des déplacements
     * @param arm  multiplie celle du mât, de la tête et du bras
     */
    public MotionPlanner(Pose from, double roll, double arm) {
        this.pose = from;
        this.roll = roll;
        this.arm = arm;
        frames.add(new Motion.Frame(0, from, Ease.SMOOTH));
    }

    private void to(Pose next, double duration, Ease ease) {
        to(next, duration, ease, List.of());
    }

    private void to(Pose next, double duration, Ease ease, List<Integer> rise) {
        if (next.equals(pose)) {
            return;
        }
        boolean moves = next.x() != pose.x() || next.y() != pose.y() || next.z() != pose.z() || next.yaw() != pose.yaw();
        seconds += duration * (moves ? roll : arm);
        int last = frames.get(frames.size() - 1).tick();
        frames.add(new Motion.Frame(Math.max(last + 1, (int) Math.round(seconds * 20)), next, ease, rise));
        pose = next;
    }

    public static float yaw(int dir) {
        return dir * 90F;
    }

    public MotionPlanner retract() {
        to(pose.reach(0), ARM, Ease.SMOOTH);
        return this;
    }

    /** Roule le long du chemin (première case : celle où l'on est). Entre dans un Garage en marche arrière. */
    public MotionPlanner roll(List<Cell> path, RailMap rails) {
        if (path.size() < 2) {
            return this;
        }
        retract();
        mast(0, pose.yaw());
        int i = 0;
        while (i < path.size() - 1) {
            int dir = path.get(i).dirTo(path.get(i + 1));
            int j = i + 1;
            if (dir < 0) {
                while (j < path.size() - 1 && path.get(j).dirTo(path.get(j + 1)) < 0) {
                    j++;
                }
                to(pose.at(pose.x(), rails.floor(path.get(j)), pose.z()), Math.abs(path.get(j).y() - path.get(i).y()) * LIFT, Ease.SMOOTH);
                i = j;
                continue;
            }
            boolean backwards = rails.isDock(path.get(j));
            while (!backwards && j < path.size() - 1 && path.get(j).dirTo(path.get(j + 1)) == dir && !rails.isDock(path.get(j + 1))) {
                j++;
            }
            float yaw = yaw(backwards ? (dir + 2) % 4 : dir);
            if (Math.abs(Pose.turnBetween(pose.yaw(), yaw)) > 0.5F) {
                to(pose.turned(yaw, yaw), TURN, Ease.SMOOTH);
            }
            Cell c = path.get(j);
            to(pose.at(c.x() + 0.5, rails.floor(c), c.z() + 0.5), Motion.rollSeconds(j - i), Ease.ROLL, rise(path.subList(i, j + 1), dir, rails));
            i = j;
        }
        return this;
    }

    /** Relevé du sol, du centre de la première case au centre de la dernière. */
    private static List<Integer> rise(List<Cell> run, int dir, RailMap rails) {
        List<Integer> out = new ArrayList<>();
        int base = (int) Math.round(rails.floor(run.get(0)) * 2);
        for (Cell c : run) {
            out.add((int) Math.round(rails.floor(c) * 2) - base);
            out.add((c.y() + (rails.shape(c).up() == dir ? 1 : 0)) * 2 - base);
        }
        out.remove(out.size() - 1); // le bord de la dernière case n'est pas parcouru
        return out.stream().allMatch(h -> h == 0) ? List.of() : List.copyOf(out);
    }

    /** Finit d'arriver au centre d'une case voisine : la voie a changé devant ou sous le robot. */
    public MotionPlanner settle(Cell c, double floor) {
        double d = Math.abs(c.x() + 0.5 - pose.x()) + Math.abs(c.z() + 0.5 - pose.z());
        to(pose.at(c.x() + 0.5, floor, c.z() + 0.5), Math.max(Motion.rollSeconds(d), Math.abs(floor - pose.y()) * LIFT), Ease.SMOOTH);
        return this;
    }

    /** Lève ou baisse le mât en tournant la tête. */
    public MotionPlanner mast(float level, float headYaw) {
        double up = Math.abs(level - pose.mast()) * MAST_PER_LEVEL;
        boolean turn = Math.abs(Pose.turnBetween(pose.armYaw(), headYaw)) > 0.5F;
        if (up > 0 || turn) {
            to(pose.raised(level, headYaw), Math.max(up > 0 ? Math.max(up, MIN_MAST) : 0, turn ? HEAD : 0), Ease.SMOOTH);
        }
        return this;
    }

    public MotionPlanner extend() {
        to(pose.reach(1), ARM, Ease.SMOOTH);
        return this;
    }

    public Motion build(long now) {
        return new Motion(now, frames);
    }
}
