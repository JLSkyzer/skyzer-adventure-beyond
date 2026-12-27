package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.warehouse.rail.Cell;
import fr.eriniumgroup.skyzer.warehouse.rail.RailMap;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RailMapTest {

    static Cell c(int x, int z) {
        return new Cell(x, 0, z);
    }

    @Test
    void ligneDroite() {
        Set<Cell> s = new HashSet<>();
        for (int x = 0; x < 10; x++) {
            s.add(c(x, 0));
        }
        RailMap m = new RailMap(s, Map.of());
        assertEquals(10, m.path(c(0, 0), c(9, 0)).size());
        assertTrue(m.path(c(0, 0), c(20, 0)).isEmpty());
        assertEquals(List.of(c(3, 0)), m.path(c(3, 0), c(3, 0)));
    }

    /** À longueur égale, un seul virage plutôt qu'un escalier. */
    @Test
    void moinsDeVirages() {
        Set<Cell> s = new HashSet<>();
        for (int x = 0; x < 6; x++) {
            for (int z = 0; z < 6; z++) {
                s.add(c(x, z));
            }
        }
        List<Cell> p = new RailMap(s, Map.of()).path(c(0, 0), c(5, 5));
        int turns = 0;
        for (int i = 2; i < p.size(); i++) {
            turns += p.get(i - 2).dirTo(p.get(i - 1)) != p.get(i - 1).dirTo(p.get(i)) ? 1 : 0;
        }
        assertEquals(11, p.size());
        assertEquals(1, turns);
    }

    /** Une pente relie deux étages par ses bouts seulement. */
    @Test
    void penteMonteDUnEtage() {
        Cell low = c(0, 0), slope = c(1, 0), high = new Cell(2, 1, 0), beside = c(1, 1), under = c(2, 0);
        RailMap m = new RailMap(Map.of(low, RailMap.Shape.FLAT, slope, RailMap.Shape.slope(3), high, RailMap.Shape.FLAT, beside, RailMap.Shape.FLAT,
                under, RailMap.Shape.FLAT), Map.of());
        assertEquals(List.of(low, slope, high), m.path(low, high));
        assertEquals(List.of(high, slope, low), m.path(high, low));
        assertTrue(m.path(low, beside).isEmpty());
        assertTrue(m.path(low, under).isEmpty());
        assertEquals(0.5, m.floor(slope));
    }

    @Test
    void monteChargeDessertChaqueEtage() {
        Map<Cell, RailMap.Shape> s = new java.util.HashMap<>();
        for (int y = 0; y < 5; y++) {
            s.put(new Cell(1, y, 0), RailMap.Shape.LIFT);
        }
        s.put(c(0, 0), RailMap.Shape.FLAT);
        s.put(new Cell(2, 4, 0), RailMap.Shape.FLAT);
        RailMap m = new RailMap(s, Map.of());
        assertEquals(7, m.path(c(0, 0), new Cell(2, 4, 0)).size());
        assertEquals(7, m.path(new Cell(2, 4, 0), c(0, 0)).size());
    }

    /** Une boucle à sens unique se parcourt dans un seul sens ; une impasse à sens unique ne permet pas de revenir. */
    @Test
    void sensUnique() {
        Cell g = c(-1, 0);
        Map<Cell, RailMap.Shape> s = new java.util.HashMap<>();
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 2; z++) {
                s.put(c(x, z), RailMap.Shape.FLAT);
            }
        }
        s.put(c(1, 0), RailMap.Shape.oneWay(3));
        RailMap loop = new RailMap(s, Map.of(g, c(0, 0)));
        assertEquals(List.of(c(0, 0), c(1, 0), c(2, 0)), loop.path(c(0, 0), c(2, 0)));
        assertEquals(5, loop.path(c(2, 0), c(0, 0)).size());
        assertTrue(loop.roundTrip(g).contains(c(2, 0)));
        s.remove(c(1, 1));
        RailMap dead = new RailMap(s, Map.of(g, c(0, 0)));
        assertTrue(!dead.path(g, c(2, 0)).isEmpty());
        assertTrue(!dead.roundTrip(g).contains(c(2, 0)));
    }

    @Test
    void feuRouge() {
        RailMap m = new RailMap(Map.of(c(0, 0), RailMap.Shape.FLAT, c(1, 0), RailMap.Shape.signal(1, true), c(2, 0), RailMap.Shape.FLAT), Map.of());
        assertTrue(m.path(c(0, 0), c(2, 0)).isEmpty());
        assertTrue(!m.secondsFrom(c(0, 0)).isEmpty() && m.secondsFrom(c(0, 0)).containsKey(c(2, 0)));
        m.signal(c(1, 0), false);
        assertEquals(3, m.path(c(0, 0), c(2, 0)).size());
    }

    /** On n'entre dans un Garage que par sa porte. */
    @Test
    void garageParSaPorte() {
        Set<Cell> s = Set.of(c(0, 0), c(1, 0), c(1, 1), c(0, 1));
        RailMap m = new RailMap(s, Map.of(c(2, 0), c(1, 0), c(0, 2), c(0, 1)));
        assertEquals(List.of(c(2, 0), c(1, 0)), m.path(c(2, 0), c(1, 0)));
        assertTrue(m.neighbours(c(1, 0)).contains(c(2, 0)));
        assertEquals(List.of(c(0, 1)), m.neighbours(c(0, 2)));
    }
}
