package fr.eriniumgroup.skyzer.web;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class RateLimiterTest {

    private final AtomicLong clock = new AtomicLong(1_000);
    private final RateLimiter limiter = new RateLimiter(20, clock::get);
    private final UUID player = UUID.randomUUID();

    private int accepted(int tries) {
        int n = 0;
        for (int i = 0; i < tries; i++) {
            if (limiter.tryAcquire(player)) {
                n++;
            }
        }
        return n;
    }

    @Test
    void vingtParSeconde() {
        assertEquals(20, accepted(21));
        clock.addAndGet(1_000);
        assertEquals(20, accepted(30));
    }

    @Test
    void pasDeCumulAuDelaDeVingt() {
        clock.addAndGet(10_000);
        assertEquals(20, accepted(50));
    }

    @Test
    void joueursIndependants() {
        assertEquals(20, accepted(25));
        assertTrue(limiter.tryAcquire(UUID.randomUUID()));
    }
}
