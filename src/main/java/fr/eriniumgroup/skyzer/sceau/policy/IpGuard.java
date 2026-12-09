package fr.eriniumgroup.skyzer.sceau.policy;

import fr.eriniumgroup.skyzer.sceau.SceauRules;

import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/** Anti-force brute par adresse IP : 5 échecs cumulés puis verrou 1 min, 5 min, 30 min. Fil serveur seulement. */
public final class IpGuard {

    public record Status(boolean locked, long remainingMillis, int level) {}

    private static final class State {
        int failures;
        int level;
        long lockedUntil;
        long lastFailure;
        boolean seen;
    }

    private final LongSupplier clock;
    private final SceauRules rules;
    private final Map<String, State> states = new HashMap<>();

    public IpGuard(LongSupplier clock, SceauRules rules) {
        this.clock = clock;
        this.rules = rules;
    }

    private State state(String ip) {
        State s = states.computeIfAbsent(ip, k -> new State());
        long now = clock.getAsLong();
        if (s.seen && now - s.lastFailure > rules.lockResetMillis() && now >= s.lockedUntil) {
            s.failures = 0;
            s.level = 0;
        }
        return s;
    }

    public Status status(String ip) {
        State s = state(ip);
        long left = s.lockedUntil - clock.getAsLong();
        return new Status(left > 0, Math.max(0, left), s.level);
    }

    /** Vrai si cet échec verrouille l'IP (il faut alors déconnecter). */
    public boolean recordFailure(String ip) {
        State s = state(ip);
        long now = clock.getAsLong();
        s.lastFailure = now;
        s.seen = true;
        if (++s.failures < rules.maxAttempts()) {
            return false;
        }
        s.failures = 0;
        s.level = Math.min(s.level + 1, rules.lockMillis().length);
        s.lockedUntil = now + rules.lockMillis()[s.level - 1];
        return true;
    }

    public void recordSuccess(String ip) {
        states.remove(ip);
    }
}
