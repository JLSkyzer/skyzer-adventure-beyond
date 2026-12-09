package fr.eriniumgroup.skyzer.web;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WebSlotZoneTest {

    @Test
    void dimensionsEtAppartenance() {
        WebSlotZone z = new WebSlotZone("inv", 7, 83, 9, 3);
        assertEquals(162, z.width());
        assertEquals(54, z.height());
        assertTrue(z.contains(8, 84));
        assertTrue(z.contains(152, 120));
        assertFalse(z.contains(170, 84));
    }

    @Test
    void zoneVideRefusee() {
        assertThrows(IllegalArgumentException.class, () -> new WebSlotZone("a", 0, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new WebSlotZone("a", 0, 0, 1, -1));
    }
}
