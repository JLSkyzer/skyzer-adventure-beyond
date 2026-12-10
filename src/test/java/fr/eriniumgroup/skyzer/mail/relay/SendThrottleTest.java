package fr.eriniumgroup.skyzer.mail.relay;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SendThrottleTest {

    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2);

    @Test
    void delaiParCoupleOriente() {
        SendThrottle t = new SendThrottle();
        assertTrue(t.ready(A, B, 1_000, 500));
        t.sent(A, B, 1_000);
        assertFalse(t.ready(A, B, 1_499, 500));
        assertTrue(t.ready(B, A, 1_499, 500));
        assertTrue(t.ready(A, B, 1_500, 500));
        assertTrue(t.ready(A, B, 1_000, 0));
    }
}
