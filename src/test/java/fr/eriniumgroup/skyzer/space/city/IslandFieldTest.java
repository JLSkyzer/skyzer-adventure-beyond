package fr.eriniumgroup.skyzer.space.city;

import fr.eriniumgroup.skyzer.space.city.layout.BridgeSpan;
import fr.eriniumgroup.skyzer.space.city.layout.CityAnchors;
import fr.eriniumgroup.skyzer.space.city.layout.CityLayout;
import fr.eriniumgroup.skyzer.space.city.layout.Island;
import fr.eriniumgroup.skyzer.space.city.layout.IslandField;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IslandFieldTest {

    @Test
    void deterministe() {
        IslandField a = new IslandField(42), b = new IslandField(42);
        for (int x = -500; x < 500; x += 7) {
            for (int z = -500; z < 500; z += 7) {
                assertArrayEquals(a.column(x, z), b.column(x, z));
            }
        }
    }

    @Test
    void ancresSansTrou() {
        IslandField f = new IslandField(42);
        for (CityAnchors a : CityAnchors.values()) {
            int r = a.radius() - 2;
            for (int dx = -r; dx < r; dx++) {
                for (int dz = -r; dz < r; dz++) {
                    if (dx * dx + dz * dz > r * r) {
                        continue;
                    }
                    int[] c = f.column(a.x() + dx, a.z() + dz);
                    assertNotNull(c);
                    assertEquals(CityAnchors.TOP_Y, c[1]);
                    assertTrue(c[0] < c[1]);
                }
            }
        }
    }

    /** Les voisins d'une cellule suffisent : un voisinage élargi (autre « chunk ») donne la même colonne. */
    @Test
    void aucuneCoutureAuxFrontieresDeCellule() {
        IslandField f = new IslandField(7);
        for (int z = -1500; z < 1500; z += 5) {
            for (int x = -1536; x < 1536; x += IslandField.CELL) {
                var wide = new java.util.LinkedHashSet<>(f.islandsNear(x - 1, z));
                wide.addAll(f.islandsNear(x, z));
                var list = java.util.List.copyOf(wide);
                assertArrayEquals(f.column(x - 1, z, list), f.column(x - 1, z), "couture x=" + x + " z=" + z);
                assertArrayEquals(f.column(x, z, list), f.column(x, z), "couture x=" + x + " z=" + z);
            }
        }
    }

    @Test
    void plusDenseAuCentre() {
        IslandField f = new IslandField(3);
        assertTrue(couverture(f, 0, 0, 800) > 2 * couverture(f, 2200, 0, 800));
    }

    @Test
    void rienAuDelaDe3000() {
        IslandField f = new IslandField(3);
        for (int z = -100; z < 100; z += 5) {
            assertNull(f.column(3200, z));
        }
    }

    @Test
    void pasDIleAleatoireSurUneAncre() {
        IslandField f = new IslandField(9);
        for (Island i : f.islandsNear(0, -384)) {
            if (!i.anchor()) {
                assertTrue(Math.hypot(i.cx(), i.cz() + 384) >= 48 + 40);
            }
        }
    }

    @Test
    void aucuneIleNeBoucheUnPont() {
        for (long seed = 0; seed < 5; seed++) {
            IslandField f = new IslandField(seed);
            for (BridgeSpan b : CityLayout.BRIDGES) {
                int n = Math.max(Math.abs(b.x2() - b.x1()), Math.abs(b.z2() - b.z1()));
                for (int i = 8; i < n - 8; i++) {
                    int x = b.x1() + Integer.signum(b.x2() - b.x1()) * i;
                    int z = b.z1() + Integer.signum(b.z2() - b.z1()) * i;
                    int[] c = f.column(x, z);
                    assertTrue(c == null || c[1] < b.y() || c[0] > b.y() + 3, b.id() + " bouché en " + x + " " + z);
                }
            }
        }
    }

    private static double couverture(IslandField f, int cx, int cz, int side) {
        int n = 0, hit = 0;
        for (int x = cx - side / 2; x < cx + side / 2; x += 8) {
            for (int z = cz - side / 2; z < cz + side / 2; z += 8) {
                n++;
                if (f.column(x, z) != null) {
                    hit++;
                }
            }
        }
        return (double) hit / n;
    }
}
