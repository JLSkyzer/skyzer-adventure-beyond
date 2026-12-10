package fr.eriniumgroup.skyzer.world.guardian;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AbilityClockTest {

    @Test
    void recharge() {
        AbilityClock c = new AbilityClock(160);
        assertTrue(c.tryUse(1000, 1.0));
        assertFalse(c.tryUse(1159, 1.0));
        assertTrue(c.tryUse(1160, 1.0));
    }

    @Test
    void facteurDeSurchauffe() {
        AbilityClock c = new AbilityClock(100);
        c.tryUse(0, 0.7);
        assertFalse(c.tryUse(69, 0.7));
        assertTrue(c.tryUse(70, 0.7));
    }
}
