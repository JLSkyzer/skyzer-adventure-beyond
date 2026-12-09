package fr.eriniumgroup.skyzer.world.entity.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TickThrottleTest {

    @Test
    void auPlusUneFoisParIntervalle() {
        TickThrottle t = new TickThrottle(20);
        assertTrue(t.ready(0));
        assertFalse(t.ready(19));
        assertTrue(t.ready(20));
        t.reset();
        assertTrue(t.ready(21));
    }

    @Test
    void intervalleInvalide() {
        assertThrows(IllegalArgumentException.class, () -> new TickThrottle(0));
    }
}
