package fr.eriniumgroup.skyzer.world.guardian;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ApproxDirectionTest {

    @Test
    void huitVents() {
        assertEquals("skyzer_beyond.direction.ne", ApproxDirection.eightWind(100, -100));
        assertEquals("skyzer_beyond.direction.s", ApproxDirection.eightWind(0, 50));
        assertEquals("skyzer_beyond.direction.n", ApproxDirection.eightWind(0, -50));
        assertEquals("skyzer_beyond.direction.w", ApproxDirection.eightWind(-50, 0));
    }

    @Test
    void distanceArrondie() {
        assertEquals(2000, ApproxDirection.roundDistance(1876, 250));
    }
}
