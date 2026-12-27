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

    /** Une pente se monte et se descend sans à-coup, sans jamais s'enfoncer dans le rail. */
    @Test
    void penteSansACoup() {
        Map<Cell, RailMap.Shape> s = new java.util.HashMap<>();
        for (int x = 0; x < 3; x++) {
            s.put(new Cell(x, 0, 0), RailMap.Shape.FLAT);
            s.put(new Cell(x + 5, 2, 0), RailMap.Shape.FLAT);
        }
        s.put(new Cell(3, 0, 0), RailMap.Shape.slope(3));
        s.put(new Cell(4, 1, 0), RailMap.Shape.slope(3));
        RailMap m = new RailMap(s, Map.of());
        List<Cell> path = m.path(new Cell(0, 0, 0), new Cell(7, 2, 0));
        for (boolean up : new boolean[] {true, false}) {
            List<Cell> way = new java.util.ArrayList<>(path);
            if (!up) {
                java.util.Collections.reverse(way);
            }
            Motion go = new MotionPlanner(new Pose(way.get(0).x() + 0.5, way.get(0).y(), 0.5, up ? 270 : 90, 0, 270, 0), 1).roll(way, m).build(0);
            Pose before = go.at(0);
            float steep = 0;
            for (double t = 0; t <= go.end(); t += 0.25) {
                Pose p = go.at(t);
                assertTrue(Math.abs(p.y() - before.y()) < 0.05, "saut à " + t);
                double floor = Math.max(0, Math.min(2, p.x() - 3));
                assertEquals(floor, p.y(), 0.21, "à x = " + p.x());
                steep = Math.max(steep, Math.abs(go.climb(t)));
                assertTrue(go.climb(t) * (up ? 1 : -1) > -1e-3);
                before = p;
            }
            assertEquals(45, steep, 0.5);
            assertEquals(up ? 2 : 0, go.last().y());
        }
    }

    /** Dans un monte-charge : il entre, monte sans pivoter ni rouler, puis ressort. */
    @Test
    void monteCharge() {
        Map<Cell, RailMap.Shape> s = new java.util.HashMap<>();
        s.put(new Cell(0, 0, 0), RailMap.Shape.FLAT);
        for (int y = 0; y < 4; y++) {
            s.put(new Cell(1, y, 0), RailMap.Shape.LIFT);
        }
        s.put(new Cell(1, 3, 1), RailMap.Shape.FLAT);
        RailMap m = new RailMap(s, Map.of());
        Motion go = new MotionPlanner(new Pose(0.5, 0, 0.5, 270, 0, 270, 0), 1).roll(m.path(new Cell(0, 0, 0), new Cell(1, 3, 1)), m).build(0);
        assertEquals(new Pose(1.5, 3, 1.5, 0, 0, 0, 0), go.last());
        Pose before = go.at(0);
        for (double t = 0; t <= go.end(); t += 0.25) {
            Pose p = go.at(t);
            boolean rises = Math.abs(p.y() - before.y()) > 1e-6, moves = Math.abs(p.x() - before.x()) + Math.abs(p.z() - before.z()) > 1e-6;
            assertTrue(!rises || !moves && p.x() == 1.5 && p.z() == 0.5);
            before = p;
        }
    }

    /** Un moteur rapide n'accélère que la route, un bras rapide que le mât, la tête et le bras. */
    @Test
    void ameliorationsSeparees() {
        List<Cell> path = List.of(new Cell(0, 0, 0), new Cell(1, 0, 0), new Cell(2, 0, 0), new Cell(3, 0, 0));
        RailMap m = new RailMap(new HashSet<>(path), Map.of());
        Pose from = new Pose(0.5, 0, 0.5, 270, 0, 270, 0);
        double road = new MotionPlanner(from, 1).roll(path, m).build(0).end(), reach = new MotionPlanner(from, 1).mast(8, 0).extend().build(0).end();
        assertEquals(road / 2, new MotionPlanner(from, 0.5, 1).roll(path, m).build(0).end(), 1);
        assertEquals(road, new MotionPlanner(from, 1, 0.5).roll(path, m).build(0).end(), 1);
        assertEquals(reach / 2, new MotionPlanner(from, 1, 0.5).mast(8, 0).extend().build(0).end(), 1);
        assertEquals(reach, new MotionPlanner(from, 0.5, 1).mast(8, 0).extend().build(0).end(), 1);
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
