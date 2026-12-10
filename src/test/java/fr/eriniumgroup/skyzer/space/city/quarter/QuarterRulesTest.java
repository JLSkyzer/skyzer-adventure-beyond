package fr.eriniumgroup.skyzer.space.city.quarter;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuarterRulesTest {

    private static final long HOUR = 3_600_000L;

    @Test
    void delaiPersonnelSaufBonusDeResonance() {
        assertTrue(QuarterRules.available(10, 0, HOUR, false), "jamais réussi");
        assertFalse(QuarterRules.available(HOUR, 1, HOUR, false));
        assertTrue(QuarterRules.available(HOUR + 1, 1, HOUR, false));
        assertTrue(QuarterRules.available(2, 1, HOUR, true), "la Résonance ouvre le défi sans délai");
    }

    @Test
    void minutesRestantesArrondiesAuDessus() {
        assertEquals(60, QuarterRules.minutesLeft(1, 1, HOUR));
        assertEquals(1, QuarterRules.minutesLeft(HOUR, 1, HOUR));
        assertEquals(0, QuarterRules.minutesLeft(HOUR + 1, 1, HOUR));
    }

    @Test
    void bossApresLesQuatreQuartiers() {
        EnumSet<Quarter> three = EnumSet.of(Quarter.MARKET, Quarter.WORKSHOP, Quarter.OBSERVATORY);
        assertFalse(QuarterRules.bossUnlocked(three, true));
        assertTrue(QuarterRules.bossUnlocked(three, false));
        three.add(Quarter.GARDENS);
        assertTrue(QuarterRules.bossUnlocked(three, true));
    }

    @Test
    void vagues() {
        assertArrayEquals(new int[] {3, 5, 7}, QuarterRules.waves(3, 2, 3));
    }
}
