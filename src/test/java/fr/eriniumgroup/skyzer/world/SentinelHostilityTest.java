package fr.eriniumgroup.skyzer.world;

import fr.eriniumgroup.skyzer.world.sentinel.SentinelHostility;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SentinelHostilityTest {

    @Test
    void neutreSaufPillardOuAgresseur() {
        assertFalse(SentinelHostility.shouldTarget(false, false, false, false));
        assertTrue(SentinelHostility.shouldTarget(true, false, false, false));
        assertTrue(SentinelHostility.shouldTarget(false, false, true, false));
    }

    @Test
    void lAlerteElargitLaPorteeSansRendreCoupable() {
        assertFalse(SentinelHostility.shouldTarget(false, true, false, false));
        assertEquals(16, SentinelHostility.range(false));
        assertEquals(32, SentinelHostility.range(true));
    }

    @Test
    void leProvocateurEstCiblableAussiLoinQuEnAlerte() {
        assertEquals(32, SentinelHostility.range(false, true));
        assertEquals(16, SentinelHostility.range(false, false));
        assertEquals(32, SentinelHostility.range(true, false));
    }

    @Test
    void jamaisUnCreatifOuUnSpectateur() {
        assertFalse(SentinelHostility.shouldTarget(true, true, true, true));
    }
}
