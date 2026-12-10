package fr.eriniumgroup.skyzer.space.city.event;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CityEventSchedulerTest {

    @Test
    void prochaineDateEntreLesBornesMemeInversees() {
        assertEquals(1100, CityEventScheduler.next(100, 1000, 2000, (a, b) -> a));
        assertEquals(2100, CityEventScheduler.next(100, 2000, 1000, (a, b) -> b));
        assertEquals(101, CityEventScheduler.next(100, 0, 0, (a, b) -> a));
    }

    @Test
    void rienSansJoueurNiSiCoupe() {
        assertTrue(CityEventScheduler.shouldStart(100, 100, 1, true));
        assertFalse(CityEventScheduler.shouldStart(99, 100, 1, true));
        assertFalse(CityEventScheduler.shouldStart(100, 100, 0, true));
        assertFalse(CityEventScheduler.shouldStart(100, 100, 1, false));
        assertFalse(CityEventScheduler.shouldStart(100, 0, 1, true));
        assertEquals(1300, CityEventScheduler.postpone(100));
    }
}
