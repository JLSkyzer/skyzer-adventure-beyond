package fr.eriniumgroup.skyzer.world.guardian;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GuardianPhasesTest {

    @Test
    void seuilsSeve() {
        float[] t = {0.5f};
        assertEquals(0, GuardianPhases.phaseFor(1.0f, t));
        assertEquals(0, GuardianPhases.phaseFor(0.51f, t));
        assertEquals(1, GuardianPhases.phaseFor(0.5f, t));
        assertEquals(1, GuardianPhases.phaseFor(0.0f, t));
    }

    @Test
    void seuilsEngrenage() {
        float[] t = {0.66f, 0.33f};
        assertEquals(0, GuardianPhases.phaseFor(0.9f, t));
        assertEquals(1, GuardianPhases.phaseFor(0.5f, t));
        assertEquals(2, GuardianPhases.phaseFor(0.33f, t));
    }
}
