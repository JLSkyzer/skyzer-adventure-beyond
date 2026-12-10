package fr.eriniumgroup.skyzer.space;

import fr.eriniumgroup.skyzer.space.event.MeteorScheduler;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MeteorSchedulerTest {

    @Test
    void lePremierCreneauResteDansLesBornes() {
        assertEquals(1100, MeteorScheduler.nextStart(1000, 100, 200, (a, b) -> a));
        assertEquals(1200, MeteorScheduler.nextStart(1000, 100, 200, (a, b) -> b));
        // bornes inversées dans la configuration : le minimum fait foi
        assertEquals(1500, MeteorScheduler.nextStart(1000, 500, 200, (a, b) -> b));
    }

    @Test
    void pasDePluieSansJoueurSurLaLune() {
        assertFalse(MeteorScheduler.shouldStart(100, 100, 0));
        assertFalse(MeteorScheduler.shouldStart(99, 100, 1));
        assertTrue(MeteorScheduler.shouldStart(100, 100, 1));
        assertEquals(1300, MeteorScheduler.postpone(100));
    }
}
