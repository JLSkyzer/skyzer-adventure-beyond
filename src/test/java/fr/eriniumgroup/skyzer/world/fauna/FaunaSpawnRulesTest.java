package fr.eriniumgroup.skyzer.world.fauna;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FaunaSpawnRulesTest {

    @Test
    void chanceNulleOuCertaine() {
        assertFalse(FaunaSpawnRules.passesChance(0, 0));
        assertTrue(FaunaSpawnRules.passesChance(1, 0.999999));
    }

    @Test
    void laNuitVaDe13000A23000EtSeRepete() {
        assertFalse(FaunaSpawnRules.isNightTime(12_999));
        assertTrue(FaunaSpawnRules.isNightTime(13_000));
        assertTrue(FaunaSpawnRules.isNightTime(24_000 + 22_999));
        assertFalse(FaunaSpawnRules.isNightTime(23_000));
    }

    @Test
    void sousTerreSansCielEtAssezBas() {
        assertTrue(FaunaSpawnRules.underground(32, 48, false));
        assertFalse(FaunaSpawnRules.underground(64, 48, false));
        assertFalse(FaunaSpawnRules.underground(32, 48, true));
    }
}
