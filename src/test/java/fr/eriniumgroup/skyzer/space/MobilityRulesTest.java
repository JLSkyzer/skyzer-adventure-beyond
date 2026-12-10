package fr.eriniumgroup.skyzer.space;

import fr.eriniumgroup.skyzer.space.equipment.MobilityRules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MobilityRulesTest {

    @Test
    void leParachuteSouvreEnChuteSeulement() {
        assertTrue(MobilityRules.parachuteDeploys(true, false, 5, -0.8, 4));
        assertFalse(MobilityRules.parachuteDeploys(false, false, 5, -0.8, 4));
        assertFalse(MobilityRules.parachuteDeploys(true, true, 5, -0.8, 4));
        assertFalse(MobilityRules.parachuteDeploys(true, false, 3, -0.8, 4));
        assertFalse(MobilityRules.parachuteDeploys(true, false, 5, 0.2, 4));
    }

    @Test
    void lesVitessesSontBornees() {
        assertEquals(-0.3, MobilityRules.clampFall(-2, 0.3));
        assertEquals(0.4, MobilityRules.clampFall(0.4, 0.3));
        assertArrayEquals(new double[] {0.3, 0.4}, MobilityRules.capHorizontal(3, 4, 0.5), 1e-9);
        assertArrayEquals(new double[] {0, 0}, MobilityRules.capHorizontal(0, 0, 0.5));
    }

    @Test
    void leCombatVerrouillePuisRelache() {
        assertTrue(MobilityRules.combatLocked(150, 100, 100, false));
        assertFalse(MobilityRules.combatLocked(200, 100, 100, false));
        assertFalse(MobilityRules.combatLocked(150, 100, 100, true));
    }

    @Test
    void leSautPropulseRespecteDelaiEtQuota() {
        assertTrue(MobilityRules.canBoost(100, 0, 40, 0, 2, false));
        assertFalse(MobilityRules.canBoost(30, 0, 40, 0, 2, false));
        assertFalse(MobilityRules.canBoost(100, 0, 40, 2, 2, false));
        assertFalse(MobilityRules.canBoost(100, 0, 40, 0, 2, true));
        assertTrue(MobilityRules.canBoost(10, 5000, 40, 0, 2, false));
        assertFalse(MobilityRules.canThrust(39, 40));
        assertTrue(MobilityRules.canThrust(40, 40));
    }
}
