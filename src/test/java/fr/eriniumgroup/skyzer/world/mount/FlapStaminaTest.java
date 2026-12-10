package fr.eriniumgroup.skyzer.world.mount;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlapStaminaTest {

    @Test
    void sepuisePuisRevientAuSol() {
        FlapStamina s = new FlapStamina(2, 3);
        assertTrue(s.tryFlap());
        assertTrue(s.tryFlap());
        assertFalse(s.tryFlap());
        s.tickOnGround();
        s.tickOnGround();
        assertEquals(0, s.remaining());
        s.tickOnGround();
        assertEquals(1, s.remaining());
    }

    @Test
    void uneSauvegardeEstBornee() {
        FlapStamina s = new FlapStamina(5, 60);
        s.restore(99);
        assertEquals(5, s.remaining());
        s.restore(-1);
        assertEquals(0, s.remaining());
    }
}
