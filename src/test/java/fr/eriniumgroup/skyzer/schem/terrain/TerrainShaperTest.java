package fr.eriniumgroup.skyzer.schem.terrain;

import fr.eriniumgroup.skyzer.schem.SchemFile;
import fr.eriniumgroup.skyzer.schem.SchemReader;
import fr.eriniumgroup.skyzer.schem.terrain.TerrainShaper.FillLayer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import static fr.eriniumgroup.skyzer.schem.terrain.TerrainShaper.LayerKind.*;
import static org.junit.jupiter.api.Assertions.*;

class TerrainShaperTest {

    private static final int N = 80, C = 40;

    private static HeightGrid grille(java.util.function.IntBinaryOperator h) {
        int[][] g = new int[N][N];
        for (int x = 0; x < N; x++) {
            for (int z = 0; z < N; z++) {
                g[x][z] = h.applyAsInt(x, z);
            }
        }
        return new HeightGrid(0, 0, g);
    }

    private static boolean[][] carre(int cote) {
        boolean[][] f = new boolean[N][N];
        for (int x = C - cote / 2; x < C + cote / 2; x++) {
            for (int z = C - cote / 2; z < C + cote / 2; z++) {
                f[x][z] = true;
            }
        }
        return f;
    }

    private static void assertMaxStep(RingPlan p, int max) {
        for (int x = 0; x < N - 1; x++) {
            for (int z = 0; z < N - 1; z++) {
                assertTrue(Math.abs(p.target(x, z) - p.target(x + 1, z)) <= max, "marche en x " + x + "," + z);
                assertTrue(Math.abs(p.target(x, z) - p.target(x, z + 1)) <= max, "marche en z " + x + "," + z);
            }
        }
    }

    @Test
    void couronneSansMarche() {
        HeightGrid colline = grille((x, z) -> (int) Math.round(70 + 0.3 * Math.hypot(x - C, z - C)));
        RingPlan p = TerrainShaper.planRing(colline, carre(20), 70, 24);
        assertMaxStep(p, 1);
        int bordInt = C + 10 - 1, bordExt = C + 10 + 24;
        assertEquals(70, p.target(bordInt, C));
        assertEquals(colline.local(bordExt, C), p.target(bordExt, C));
        assertTrue(p.violations().isEmpty());
    }

    @Test
    void plat() {
        RingPlan p = TerrainShaper.planRing(grille((x, z) -> 64), carre(20), 64, 24);
        for (int x = 0; x < N; x++) {
            for (int z = 0; z < N; z++) {
                assertEquals(64, p.target(x, z));
            }
        }
    }

    @Test
    void falaiseSignalee() {
        RingPlan p = TerrainShaper.planRing(grille((x, z) -> 100), carre(20), 64, 24);
        assertFalse(p.violations().isEmpty());
    }

    @Test
    void empriseDuSpawn() throws IOException {
        try (InputStream in = TerrainShaperTest.class.getResourceAsStream("/assets/skyzer_beyond/schem/spawn_seuil_des_eveilles.schem")) {
            SchemFile spawn = SchemReader.read(in);
            boolean[][] f = TerrainShaper.footprint(spawn, 6);
            assertTrue(f[66][66]);
            assertFalse(f[0][0]);
        }
    }

    @Test
    void remplissagePierrePuisSurface() {
        assertEquals(List.of(new FillLayer(61, 66, STONE), new FillLayer(67, 69, SUBSURFACE), new FillLayer(70, 70, SURFACE)),
                TerrainShaper.fillLayers(60, 70, 1, 3));
        assertEquals(List.of(new FillLayer(61, 61, SUBSURFACE), new FillLayer(62, 62, SURFACE)), TerrainShaper.fillLayers(60, 62, 1, 3));
        assertTrue(TerrainShaper.fillLayers(60, 60, 1, 3).isEmpty());
    }
}
