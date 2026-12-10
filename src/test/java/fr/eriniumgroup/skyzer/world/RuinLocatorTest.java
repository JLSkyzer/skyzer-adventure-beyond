package fr.eriniumgroup.skyzer.world;

import fr.eriniumgroup.skyzer.world.ruin.RuinLocator;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RuinLocatorTest {

    @Test
    void cellulesTrieesParDistance() {
        List<RuinLocator.Cell> cells = RuinLocator.cells(0, 0, 36, 1);
        assertEquals(9, cells.size());
        assertEquals(new RuinLocator.Cell(0, 0), cells.get(0));
        long previous = 0;
        for (RuinLocator.Cell c : cells) {
            long d = (long) c.chunkX() * c.chunkX() + (long) c.chunkZ() * c.chunkZ();
            assertTrue(d >= previous, "tri par distance");
            previous = d;
        }
    }

    @Test
    void lesChunksNegatifsTombentDansLaBonneCase() {
        assertEquals(new RuinLocator.Cell(-36, -36), RuinLocator.cells(-1, -1, 36, 0).get(0));
    }
}
