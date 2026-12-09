package fr.eriniumgroup.skyzer.spawn.tavern;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RumorTextTest {

    @Test
    void secteurs() {
        assertEquals("north", RumorText.sector(0, -10));
        assertEquals("south_east", RumorText.sector(10, 10));
        assertEquals("east", RumorText.sector(10, 0));
        assertEquals("west", RumorText.sector(-10, 0));
        assertEquals("north_west", RumorText.sector(-10, -10));
    }

    @Test
    void arrondis() {
        assertEquals(1250, RumorText.roundTo(1130, 250)); // plan : 1000, incohérent avec 1150 pour le pas 50 : arrondi au plus proche
        assertEquals(1150, RumorText.roundTo(1130, 50));
        assertEquals(0, RumorText.roundTo(100, 250));
    }

    @Test
    void relevement() {
        assertEquals(0, RumorText.bearing(0, -100, 15));
        assertEquals(90, RumorText.bearing(100, 0, 15));
        assertEquals(180, RumorText.bearing(0, 100, 15));
        assertEquals(270, RumorText.bearing(-100, 0, 15));
    }
}
