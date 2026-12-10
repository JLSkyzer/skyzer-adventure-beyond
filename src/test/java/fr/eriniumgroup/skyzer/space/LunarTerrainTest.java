package fr.eriniumgroup.skyzer.space;

import fr.eriniumgroup.skyzer.space.moon.LunarTerrain;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LunarTerrainTest {

    private static final LunarTerrain.Params P = LunarTerrain.Params.DEFAULT;

    private static LunarTerrain terrain(long seed) {
        return new LunarTerrain(seed, P, (x, z) -> Math.sin(x * 1.7) * Math.cos(z * 1.3));
    }

    /** Premier cratère isolé : aucun voisin n'empiète sur son rebord. */
    private static LunarTerrain.Crater lone(LunarTerrain t) {
        for (int i = 0; i < 200; i++) {
            for (int j = 0; j < 200; j++) {
                LunarTerrain.Crater c = t.craterOfCell(i, j);
                if (c != null && c.radius() >= 16 && alone(t, i, j, c)) {
                    return c;
                }
            }
        }
        throw new AssertionError("aucun cratère isolé");
    }

    private static boolean alone(LunarTerrain t, int i, int j, LunarTerrain.Crater c) {
        for (int a = i - 1; a <= i + 1; a++) {
            for (int b = j - 1; b <= j + 1; b++) {
                LunarTerrain.Crater o = a == i && b == j ? null : t.craterOfCell(a, b);
                if (o != null && Math.hypot(o.cx() - c.cx(), o.cz() - c.cz()) < 1.25 * (o.radius() + c.radius())) {
                    return false;
                }
            }
        }
        return true;
    }

    @Test
    void memeGraineMemeTerrain() {
        for (int x = -300; x <= 300; x += 37) {
            assertEquals(terrain(42).height(x, -x), terrain(42).height(x, -x));
        }
    }

    @Test
    void leCratereEstCreuxEtBordeDunRebord() {
        LunarTerrain t = terrain(7);
        LunarTerrain.Crater c = lone(t);
        int center = t.height(c.cx(), c.cz());
        int rim = t.height(c.cx() + c.radius(), c.cz());
        int outside = t.height(c.cx() + (int) Math.ceil(1.25 * c.radius()), c.cz());
        assertTrue(center < rim - 3, "centre " + center + " rebord " + rim);
        assertTrue(rim >= P.baseHeight() - P.amplitude(), "rebord " + rim);
        assertTrue(rim >= outside - 2, "rebord " + rim + " dehors " + outside);
    }

    @Test
    void pasDeFalaiseDansUnCratere() {
        LunarTerrain t = terrain(7);
        LunarTerrain.Crater c = lone(t);
        for (int dx = -2 * c.radius(); dx < 2 * c.radius(); dx++) {
            int step = Math.abs(t.height(c.cx() + dx + 1, c.cz()) - t.height(c.cx() + dx, c.cz()));
            assertTrue(step <= 3, "marche de " + step + " à " + dx);
        }
    }

    @Test
    void environUnCratereSurQuatrePorteDeLaFusionite() {
        LunarTerrain t = terrain(123);
        int craters = 0;
        int rich = 0;
        for (int i = 0; i < 100; i++) {
            for (int j = 0; j < 100; j++) {
                LunarTerrain.Crater c = t.craterOfCell(i, j);
                if (c != null) {
                    craters++;
                    rich += c.fusionite() ? 1 : 0;
                }
            }
        }
        double share = rich / (double) craters;
        assertTrue(share > 0.20 && share < 0.30, "part riche " + share);
    }
}
