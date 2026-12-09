package fr.eriniumgroup.skyzer.web;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/** Seau à jetons par joueur : {@code capacity} jetons, rechargés de {@code capacity} par seconde, sans cumul au-delà. */
public final class RateLimiter {

    private static final class Bucket {
        double tokens;
        long lastMs;
    }

    private final int capacity;
    private final LongSupplier clockMs;
    private final Map<UUID, Bucket> buckets = new ConcurrentHashMap<>();

    public RateLimiter(int capacity, LongSupplier clockMs) {
        this.capacity = capacity;
        this.clockMs = clockMs;
    }

    public boolean tryAcquire(UUID player) {
        long now = clockMs.getAsLong();
        Bucket b = buckets.computeIfAbsent(player, k -> {
            Bucket nb = new Bucket();
            nb.tokens = capacity;
            nb.lastMs = now;
            return nb;
        });
        synchronized (b) {
            long elapsed = Math.max(0, now - b.lastMs);
            b.lastMs = now;
            b.tokens = Math.min(capacity, b.tokens + elapsed * capacity / 1000.0);
            if (b.tokens >= 1.0) {
                b.tokens -= 1.0;
                return true;
            }
            return false;
        }
    }

    public void forget(UUID player) {
        buckets.remove(player);
    }
}
