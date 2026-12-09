package fr.eriniumgroup.skyzer.core.progress;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReputationTiersTest {
    @Test void sansPalier() {
        assertEquals(0, ReputationTiers.tierOf(0, new long[0]));
        assertEquals(0, ReputationTiers.tierOf(1_000_000, new long[0]));
    }
    @Test void paliers() {
        long[] t = {100, 500};
        assertEquals(0, ReputationTiers.tierOf(99, t));
        assertEquals(1, ReputationTiers.tierOf(100, t));
        assertEquals(1, ReputationTiers.tierOf(499, t));
        assertEquals(2, ReputationTiers.tierOf(500, t));
        assertEquals(2, ReputationTiers.tierOf(10_000, t));
    }
    @Test void seuilsNonCroissants() {
        assertThrows(IllegalArgumentException.class, () -> ReputationTiers.set(SkyzerOrder.SEVE, new long[]{500, 100}));
        assertThrows(IllegalArgumentException.class, () -> ReputationTiers.set(SkyzerOrder.SEVE, new long[]{100, 100}));
        assertThrows(IllegalArgumentException.class, () -> ReputationTiers.set(SkyzerOrder.SEVE, new long[]{-1}));
    }
    @Test void copieDefensive() {
        long[] t = {100, 500};
        ReputationTiers.set(SkyzerOrder.ENGRENAGE, t);
        t[0] = 999;
        assertArrayEquals(new long[]{100, 500}, ReputationTiers.thresholds(SkyzerOrder.ENGRENAGE));
        ReputationTiers.set(SkyzerOrder.ENGRENAGE, new long[0]);
    }
}
