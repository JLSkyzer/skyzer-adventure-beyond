package fr.eriniumgroup.skyzer.messenger.auto;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static fr.eriniumgroup.skyzer.messenger.auto.AutoTriggerMode.COMPUTER;
import static fr.eriniumgroup.skyzer.messenger.auto.AutoTriggerMode.REDSTONE_LEVEL;
import static fr.eriniumgroup.skyzer.messenger.auto.AutoTriggerMode.REDSTONE_RISING;
import static fr.eriniumgroup.skyzer.messenger.auto.AutoTriggerMode.STORAGE_THRESHOLD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutoLogicTest {

    private static List<AutoLogic.Stock> stocks(String key, int total, int firstSlot) {
        List<AutoLogic.Stock> out = new ArrayList<>();
        for (int left = total, slot = firstSlot; left > 0; left -= 64, slot++) {
            out.add(new AutoLogic.Stock(key, slot, Math.min(64, left), 64));
        }
        return out;
    }

    private static int total(List<AutoLogic.Stock> l) {
        return l.stream().mapToInt(AutoLogic.Stock::count).sum();
    }

    @Test
    void frontMontant() {
        assertTrue(AutoLogic.shouldOrder(REDSTONE_RISING, true, false, 0, 0, true));
        assertFalse(AutoLogic.shouldOrder(REDSTONE_RISING, true, true, 0, 0, true));
    }

    @Test
    void niveau() {
        assertTrue(AutoLogic.shouldOrder(REDSTONE_LEVEL, true, true, 0, 0, true));
    }

    @Test
    void seuilDeStock() {
        assertTrue(AutoLogic.shouldOrder(STORAGE_THRESHOLD, false, false, 10, 32, true));
        assertFalse(AutoLogic.shouldOrder(STORAGE_THRESHOLD, false, false, 32, 32, true));
    }

    @Test
    void ordinateurJamaisSeul() {
        assertFalse(AutoLogic.shouldOrder(COMPUTER, true, false, 0, 99, true));
    }

    @Test
    void messagerOccupe() {
        assertFalse(AutoLogic.shouldOrder(REDSTONE_LEVEL, true, true, 0, 0, false));
    }

    @Test
    void fileBornee() {
        assertEquals(1, AutoLogic.enqueue(0, 16));
        assertEquals(16, AutoLogic.enqueue(16, 16));
        assertEquals(0, AutoLogic.enqueue(3, 0));
        assertTrue(AutoLogic.isDiscrete(REDSTONE_RISING) && AutoLogic.isDiscrete(COMPUTER));
        assertFalse(AutoLogic.isDiscrete(REDSTONE_LEVEL) || AutoLogic.isDiscrete(STORAGE_THRESHOLD));
        assertTrue(AutoLogic.risingEdge(true, false));
        assertFalse(AutoLogic.risingEdge(true, true));
    }

    @Test
    void totalSousLeSeuilRienNePart() {
        assertTrue(AutoLogic.pickShipment(ShippingMode.TOTAL_THRESHOLD, 256, stocks("fer", 255, 0), 576).isEmpty());
    }

    @Test
    void totalAuSeuilPart() {
        assertEquals(256, total(AutoLogic.pickShipment(ShippingMode.TOTAL_THRESHOLD, 256, stocks("fer", 256, 0), 576)));
    }

    @Test
    void totalPlafonneParLaSoute() {
        assertEquals(576, total(AutoLogic.pickShipment(ShippingMode.TOTAL_THRESHOLD, 256, stocks("fer", 1000, 0), 576)));
    }

    @Test
    void seuilParObjet() {
        List<AutoLogic.Stock> mixed = new ArrayList<>(stocks("fer", 63, 0));
        mixed.addAll(stocks("or", 63, 5));
        assertTrue(AutoLogic.pickShipment(ShippingMode.ITEM_THRESHOLD, 64, mixed, 576).isEmpty());
        mixed = new ArrayList<>(stocks("fer", 64, 0));
        mixed.addAll(stocks("or", 10, 5));
        List<AutoLogic.Stock> out = AutoLogic.pickShipment(ShippingMode.ITEM_THRESHOLD, 64, mixed, 576);
        assertEquals(64, total(out));
        assertTrue(out.stream().allMatch(s -> s.key().equals("fer")));
    }

    @Test
    void desQuePossible() {
        assertEquals(1, total(AutoLogic.pickShipment(ShippingMode.ASAP, 1, stocks("fer", 1, 0), 576)));
    }

    @Test
    void lesPilesEntameesSePartagentLaSoute() {
        // 2 piles de soute : 40 fer + 40 fer tiennent en deux piles regroupées, l'or n'a plus de place
        List<AutoLogic.Stock> l = new ArrayList<>(List.of(new AutoLogic.Stock("fer", 0, 40, 64),
                new AutoLogic.Stock("fer", 1, 40, 64), new AutoLogic.Stock("or", 2, 10, 64)));
        assertEquals(80, total(AutoLogic.pickShipment(ShippingMode.ASAP, 1, l, 128)));
    }
}
