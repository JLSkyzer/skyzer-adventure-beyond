package fr.eriniumgroup.skyzer.world.miniboss;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MiniBossRulesTest {

    private static boolean eligible(boolean night, boolean biome, boolean zone, double spawn, int active, long since,
                                    double nearest) {
        return MiniBossRules.eligible(night, biome, zone, spawn, 512, active, 3, since, 24_000, nearest);
    }

    @Test
    void toutesLesConditionsReunies() {
        assertTrue(eligible(true, true, false, 600, 0, Long.MAX_VALUE, Double.MAX_VALUE));
    }

    @Test
    void chaqueConditionSuffitARefuser() {
        assertFalse(eligible(false, true, false, 600, 0, 30_000, 1_000));
        assertFalse(eligible(true, false, false, 600, 0, 30_000, 1_000));
        assertFalse(eligible(true, true, true, 600, 0, 30_000, 1_000));
        assertFalse(eligible(true, true, false, 100, 0, 30_000, 1_000));
        assertFalse(eligible(true, true, false, 600, 3, 30_000, 1_000));
        assertFalse(eligible(true, true, false, 600, 0, 100, 1_000));
        assertFalse(eligible(true, true, false, 600, 0, 30_000, 100));
    }
}
