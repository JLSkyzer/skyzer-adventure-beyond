package fr.eriniumgroup.skyzer.space.city;

import fr.eriniumgroup.skyzer.space.city.layout.CityBiomes;
import fr.eriniumgroup.skyzer.space.city.layout.CityLayout;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CityLayoutTest {

    @Test
    void pontRelieLePalaisAuMarche() {
        assertEquals("palace_market", CityLayout.bridgeAt(0, 100, -200).orElseThrow().id());
        assertTrue(CityLayout.bridgeAt(2, 100, -200).isEmpty());
        assertTrue(CityLayout.bridgeAt(0, 101, -200).isEmpty());
    }

    @Test
    void chunkAvecPontNonClaimable() {
        assertTrue(CityLayout.chunkHasBridge(0, -13));
        assertFalse(CityLayout.chunkHasBridge(5, 5));
    }

    @Test
    void ilesFixesEtPontsReserves() {
        assertTrue(CityLayout.reserved(0, 0, 16));
        assertTrue(CityLayout.reserved(-384, 60, 16));
        assertTrue(CityLayout.reserved(5, -200, 16));
        assertFalse(CityLayout.reserved(300, 300, 16));
    }

    @Test
    void biomes() {
        assertEquals(CityBiomes.CITY_HEART, CityLayout.biomeAt(0, 0, 0));
        assertEquals(CityBiomes.FROZEN_GARDENS, CityLayout.biomeAt(400, 0, 0.5));
        assertEquals(CityBiomes.COLLAPSED_QUARTERS, CityLayout.biomeAt(400, 0, 0));
        assertEquals(CityBiomes.FROZEN_GARDENS, CityLayout.biomeAt(900, 0, 0));
        assertEquals(CityBiomes.FROST_ISLES, CityLayout.biomeAt(1500, 0, 0));
    }

    @Test
    void extremitesDePont() {
        var market = CityLayout.bridge("palace_market").orElseThrow();
        assertTrue(market.isAnchorEnd(0, -64));
        assertTrue(market.isAnchorEnd(1, -335));
        assertFalse(market.isAnchorEnd(0, -200));
    }
}
