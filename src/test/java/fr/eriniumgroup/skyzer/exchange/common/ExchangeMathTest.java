package fr.eriniumgroup.skyzer.exchange.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExchangeMathTest {

    @Test
    void totaux() {
        assertEquals(300, ExchangeMath.total(3, 100).getAsLong());
        assertTrue(ExchangeMath.total(0, 100).isEmpty());
        assertTrue(ExchangeMath.total(3, 0).isEmpty());
        assertTrue(ExchangeMath.total(-3, -100).isEmpty());
        assertTrue(ExchangeMath.total(Long.MAX_VALUE / 2, 3).isEmpty());
        assertEquals(1_000, ExchangeMath.orderLock(10, 100).getAsLong());
    }

    @Test
    void remboursementBorneParLaSommeBloquee() {
        assertEquals(700, ExchangeMath.refund(1_000, 7, 100));
        assertEquals(500, ExchangeMath.refund(500, 7, 100));
        assertEquals(0, ExchangeMath.refund(1_000, 0, 100));
        assertEquals(0, ExchangeMath.refund(0, 5, 100));
    }

    @Test
    void lotsComplets() {
        assertEquals(2, ExchangeMath.lotsAvailable(9, 4));
        assertEquals(0, ExchangeMath.lotsAvailable(3, 4));
        assertEquals(0, ExchangeMath.lotsAvailable(10, 0));
    }
}
