package fr.eriniumgroup.skyzer.exchange.trade;

import org.junit.jupiter.api.Test;

import static fr.eriniumgroup.skyzer.exchange.trade.TradeState.Side.A;
import static fr.eriniumgroup.skyzer.exchange.trade.TradeState.Side.B;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeStateTest {

    @Test
    void doubleValidation() {
        TradeState s = new TradeState(60);
        assertTrue(s.validate(A, 0));
        assertFalse(s.validate(A, 0), "confirmer avant que l'autre soit prêt");
        assertTrue(s.validate(B, 0));
        assertTrue(s.validate(A, 0));
        assertFalse(s.bothConfirmed());
        assertTrue(s.validate(B, 0));
        assertTrue(s.bothConfirmed());
    }

    @Test
    void uneModificationAnnuleEtVerrouille() {
        TradeState s = new TradeState(60);
        s.validate(A, 0);
        s.validate(B, 0);
        s.validate(A, 0);
        s.onOfferChanged(100);
        assertEquals(TradeState.Status.EDITING, s.status(A));
        assertEquals(TradeState.Status.EDITING, s.status(B));
        assertFalse(s.validate(A, 159));
        assertEquals(1, s.lockRemaining(159));
        assertTrue(s.validate(A, 160));
    }
}
