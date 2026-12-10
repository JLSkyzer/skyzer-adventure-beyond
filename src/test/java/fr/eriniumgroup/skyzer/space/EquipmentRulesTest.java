package fr.eriniumgroup.skyzer.space;

import fr.eriniumgroup.skyzer.space.equipment.EquipmentRules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EquipmentRulesTest {

    private static EquipmentRules.OxygenState state(boolean mask, boolean harness, boolean suit, long a, long b) {
        return new EquipmentRules.OxygenState(mask, harness, suit, a, b, 3000, 3000);
    }

    @Test
    void respirerExigeLesQuatreElements() {
        assertTrue(EquipmentRules.canBreathe(state(true, true, true, 1, 0)));
        assertTrue(EquipmentRules.canBreathe(state(true, true, true, 0, 1)));
        assertFalse(EquipmentRules.canBreathe(state(false, true, true, 100, 0)));
        assertFalse(EquipmentRules.canBreathe(state(true, false, true, 100, 0)));
        assertFalse(EquipmentRules.canBreathe(state(true, true, false, 100, 0)));
        assertFalse(EquipmentRules.canBreathe(state(true, true, true, 0, 0)));
    }

    @Test
    void sansMasqueNiHarnaisRienNestRespirable() {
        assertEquals(0, EquipmentRules.breathableAmount(state(false, true, true, 500, 500)));
        assertEquals(1000, EquipmentRules.breathableAmount(state(true, true, true, 500, 500)));
    }

    @Test
    void lesReservoirsSeVidentLunApresLautre() {
        assertEquals(0, EquipmentRules.drawIndex(10, 10));
        assertEquals(1, EquipmentRules.drawIndex(0, 10));
        assertEquals(-1, EquipmentRules.drawIndex(0, 0));
    }

    @Test
    void unTransfertNeCreeNiNePerdDoxygene() {
        assertEquals(10, EquipmentRules.transfer(8000, 0, 3000, 10));
        assertEquals(4, EquipmentRules.transfer(4, 0, 3000, 10));
        assertEquals(2, EquipmentRules.transfer(8000, 2998, 3000, 10));
        assertEquals(0, EquipmentRules.transfer(8000, 3000, 3000, 10));
        assertEquals(0, EquipmentRules.transfer(0, 0, 3000, 10));
        assertEquals(0, EquipmentRules.transfer(8000, 4000, 3000, 10));
    }

    @Test
    void protectionThermique() {
        assertEquals(0, EquipmentRules.coldLevel(false, true, false));
        assertEquals(1, EquipmentRules.coldLevel(true, false, false));
        assertEquals(2, EquipmentRules.coldLevel(true, true, false));
        assertEquals(3, EquipmentRules.coldLevel(false, false, true));
        assertTrue(EquipmentRules.heatProtected(true, false, false));
        assertTrue(EquipmentRules.heatProtected(false, true, true));
        assertFalse(EquipmentRules.heatProtected(false, false, true));
    }
}
