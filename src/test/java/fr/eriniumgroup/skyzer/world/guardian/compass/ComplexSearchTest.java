package fr.eriniumgroup.skyzer.world.guardian.compass;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ComplexSearchTest {

    @Test void anneauComplet() {
        for (int ring = 1; ring <= 5; ring++) {
            Set<String> seen = new HashSet<>();
            for (int i = 0; i < ring * 8; i++) {
                int[] c = ComplexSearch.cell(ring, i);
                assertEquals(ring, Math.max(Math.abs(c[0]), Math.abs(c[1])));
                seen.add(c[0] + "," + c[1]);
            }
            assertEquals(ring * 8, seen.size());
        }
    }
}
