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
