package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.warehouse.porter.Motion;
import fr.eriniumgroup.skyzer.warehouse.porter.MotionPlanner;
import fr.eriniumgroup.skyzer.warehouse.porter.Pose;
import fr.eriniumgroup.skyzer.warehouse.rail.Cell;
import fr.eriniumgroup.skyzer.warehouse.rail.RailMap;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MotionTest {

    private static final Cell GARAGE = new Cell(0, 0, 0);

    private static RailMap map() {
        Set<Cell> s = new HashSet<>();
        for (int x = 1; x <= 8; x++) {
            s.add(new Cell(x, 0, 0));
        }
        for (int z = 1; z <= 8; z++) {
            s.add(new Cell(8, 0, z));
        }
        return new RailMap(s, Map.of(GARAGE, new Cell(1, 0, 0)));
    }

    private static Motion trip(double slow) {
        RailMap m = map();
        List<Cell> path = m.path(GARAGE, new Cell(8, 0, 5));
        return new MotionPlanner(new Pose(0.5, 0, 0.5, 270, 0, 270, 0), slow).roll(path, m).mast(15, 270).extend().build(100);
    }

    /** Critère 77 : à chaque instant, le robot fait une seule chose ; jamais de saut. */
    @Test
    void ralentitSArretePivoteRepart() {
        Motion m = trip(1);
        Pose before = m.at(100);
        double top = 0;
        for (double t = 100; t <= m.end(); t += 0.25) {
            Pose p = m.at(t);
            double roll = Math.abs(p.x() - before.x()) + Math.abs(p.z() - before.z());
            float turn = Math.abs(Pose.turnBetween(before.yaw(), p.yaw()));
            top = Math.max(top, roll * 80);
            assertTrue(roll < 0.05, "saut de " + roll);
            assertTrue(roll < 1e-4 || turn < 1e-3, "pivote en roulant à " + t);
            assertTrue(roll < 1e-4 || p.mast() == 0 && p.arm() == 0, "roule mât levé à " + t);
            before = p;
        }
        assertEquals(3.0, top, 0.15);
        assertEquals(new Pose(8.5, 0, 5.5, 0, 15, 270, 1), m.last());
    }

    @Test
    void sansCourantQuatreFoisPlusLent() {
        assertEquals(4.0, (trip(4).end() - 100) / (double) (trip(1).end() - 100), 0.05);
    }

    /** Retour au Garage : pivote devant la porte et entre à reculons, prêt à ressortir. */
    @Test
    void rentreEnMarcheArriere() {
        RailMap m = map();
        Motion back = new MotionPlanner(new Pose(8.5, 0, 5.5, 0, 4, 270, 1), 1).roll(m.path(new Cell(8, 0, 5), GARAGE), m).build(0);
        assertEquals(new Pose(0.5, 0, 0.5, 270, 0, 270, 0), back.last());
    }

    @Test
    void memeColonneSansReplierLeMat() {
        Motion up = new MotionPlanner(new Pose(1.5, 0, 0.5, 270, 6, 0, 1), 1).retract().mast(9, 0).extend().build(0);
        for (double t = 0; t < up.end(); t += 0.5) {
            assertTrue(up.at(t).mast() >= 6);
        }
        assertEquals(50, up.end(), 1);
    }
}
