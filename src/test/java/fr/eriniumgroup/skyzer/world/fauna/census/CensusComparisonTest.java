package fr.eriniumgroup.skyzer.world.fauna.census;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CensusComparisonTest {

    private static CensusReport report(int others, int ours) {
        CensusReport r = new CensusReport();
        for (int i = 0; i < others; i++) {
            r.add("monster", "minecraft");
        }
        for (int i = 0; i < ours; i++) {
            r.add("monster", "skyzer_beyond");
        }
        return r;
    }

    private static boolean ok(CensusReport candidate) {
        return CensusComparison.verdict(report(100, 0), report(96, 0), candidate, "monster",
                CensusComparison.TOLERANCE, CensusComparison.MAX_SHARE).ok();
    }

    @Test
    void dansLaToleranceDeLaReferenceLaPlusBasse() {
        assertTrue(ok(report(87, 5)));
    }

    @Test
    void tropPeuDeMobsDesAutres() {
        assertFalse(ok(report(80, 5)));
    }

    @Test
    void nosMobsPesentTropLourd() {
        assertFalse(ok(report(87, 12)));
    }
}
