package fr.eriniumgroup.skyzer.world.guardian;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ScalingRuleTest {

    private final ScalingRule r = new ScalingRule(0.6, 0.2, 8);

    @Test
    void unJoueurMultiplicateurUn() {
        assertEquals(1.0, r.hpMultiplier(1), 1e-9);
        assertEquals(1.0, r.damageMultiplier(1), 1e-9);
    }

    @Test
    void quatreJoueurs() {
        assertEquals(2.8, r.hpMultiplier(4), 1e-9);
        assertEquals(1.6, r.damageMultiplier(4), 1e-9);
    }

    @Test
    void plafonneAMaxPlayers() {
        assertEquals(r.hpMultiplier(8), r.hpMultiplier(20), 1e-9);
    }

    @Test
    void zeroJoueurCommeUn() {
        assertEquals(1.0, r.hpMultiplier(0), 1e-9);
    }
}
