package fr.eriniumgroup.skyzer.spawn.site;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SpawnSiteFinderTest {

    private static final SiteParams P = SiteParams.defaults(63);

    private static SiteResult find(HeightSampler h, BiomeSampler b, StructureProbe s) {
        return SpawnSiteFinder.find(P, h, b, s, null);
    }

    private static final BiomeSampler NO_WATER = (x, z) -> false;
    private static final StructureProbe NO_STRUCT = (cx, cz) -> false;

    @Test
    void plat() {
        SiteResult r = find((x, z) -> 64, NO_WATER, NO_STRUCT);
        assertTrue(r.valid());
        assertEquals(0, r.x());
        assertEquals(0, r.z());
        assertEquals(64, r.baseY());
    }

    // colline de 40 blocs, rayon 50 : plus raide que celle du plan (rayon 120 donnait un relief de 10 sur 133 blocs, donc acceptée)
    @Test
    void collinesAuCentre() {
        SiteResult r = find((x, z) -> (int) Math.round(64 + 40 * Math.exp(-(x * (double) x + z * (double) z) / (50.0 * 50.0))), NO_WATER, NO_STRUCT);
        assertTrue(r.valid());
        assertTrue(Math.hypot(r.x(), r.z()) > 0);
        assertTrue(r.relief() <= 12);
    }

    @Test
    void oceanAuCentre() {
        SiteResult r = find((x, z) -> 64, (x, z) -> x < 300, NO_STRUCT);
        assertTrue(r.valid());
        assertEquals(400, r.x());
        assertEquals(0, r.z());
    }

    @Test
    void oceanPartout() {
        SiteResult r = find((x, z) -> 64, (x, z) -> true, NO_STRUCT);
        assertFalse(r.valid());
        assertTrue(r.water());
        assertTrue(r.reason().contains("water"));
    }

    // relief ≥ 63 partout (100 ± 30) : la raison est le relief et non l'eau
    @Test
    void montagnes() {
        SiteResult r = find((x, z) -> (int) Math.round(100 + 30 * Math.sin(x / 20.0) * Math.cos(z / 20.0)), NO_WATER, NO_STRUCT);
        assertFalse(r.valid());
        assertTrue(r.reason().contains("relief"));
    }

    @Test
    void structureEvitee() {
        SiteResult r = find((x, z) -> 64, NO_WATER, (cx, cz) -> cx == 0 && cz == 0);
        assertTrue(r.valid());
        assertTrue(Math.max(Math.abs(r.x()), Math.abs(r.z())) >= 66 + 32);
    }

    @Test
    void medianeEtQuantiles() {
        int[] a = new int[101];
        for (int i = 0; i < 101; i++) {
            a[i] = i;
        }
        assertEquals(10, SpawnSiteFinder.quantile(a, 0.1));
        assertEquals(90, SpawnSiteFinder.quantile(a, 0.9));
        assertEquals(50, SpawnSiteFinder.median(a));
    }

    @Test
    void sousLeNiveauDeLaMer() {
        SiteResult r = find((x, z) -> 60, NO_WATER, NO_STRUCT);
        assertFalse(r.valid());
    }
}
