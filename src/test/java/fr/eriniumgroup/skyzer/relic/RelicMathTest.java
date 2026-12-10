package fr.eriniumgroup.skyzer.relic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RelicMathTest {

    @Test
    void epinePlafonnee() {
        assertEquals(1.5f, RelicMath.thornsReturn(10f, 0.15, 3), 1e-6);
        assertEquals(3f, RelicMath.thornsReturn(40f, 0.15, 3), 1e-6);
    }

    @Test
    void airUnTickSurDeux() {
        assertEquals(0, RelicMath.breathConsumed(1, 0.5, 100));
        assertEquals(1, RelicMath.breathConsumed(1, 0.5, 101));
        assertEquals(1, RelicMath.breathConsumed(1, 1.0, 101));
    }

    @Test
    void experienceEnPlus() {
        assertEquals(2, RelicMath.bonusXp(10, 0.15, 0.4));
        assertEquals(1, RelicMath.bonusXp(10, 0.15, 0.6));
        assertEquals(0, RelicMath.bonusXp(10, 0.0, 0.0));
    }
}
