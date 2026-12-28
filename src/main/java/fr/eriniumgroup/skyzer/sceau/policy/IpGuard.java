package fr.eriniumgroup.skyzer.sceau.policy;

import fr.eriniumgroup.skyzer.sceau.SceauRules;

import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Anti-force brute : 5 échecs cumulés puis verrou 1 min, 5 min, 30 min. La clé est une adresse, ou un compte. Réussir sur un
 * pseudo n'efface que les échecs faits sur ce pseudo-là.
 */
public final class IpGuard {

    public record Status(boolean locked, long remainingMillis, int level) {}

    private static final class State {
        final Map<String, Integer> failures = new HashMap<>();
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
            s.failures.clear();
            s.level = 0;
        }
        return s;
    }

    public synchronized Status status(String ip) {
        State s = state(ip);
        long left = s.lockedUntil - clock.getAsLong();
        return new Status(left > 0, Math.max(0, left), s.level);
    }

    /** Vrai si cet échec verrouille l'adresse (il faut alors déconnecter). */
    public synchronized boolean recordFailure(String ip, String account) {
        State s = state(ip);
        long now = clock.getAsLong();
        s.lastFailure = now;
        s.seen = true;
        s.failures.merge(account, 1, Integer::sum);
        if (s.failures.values().stream().mapToInt(Integer::intValue).sum() < rules.maxAttempts()) {
            return false;
        }
        s.failures.clear();
        s.level = Math.min(s.level + 1, rules.lockMillis().length);
        s.lockedUntil = now + rules.lockMillis()[s.level - 1];
        return true;
    }

    public synchronized void recordSuccess(String ip, String account) {
        State s = states.get(ip);
        if (s == null) {
            return;
        }
        s.failures.remove(account);
        // un verrou déjà subi reste au compteur : réussir ailleurs ne rend pas de nouveaux essais
        if (s.failures.isEmpty() && s.level == 0) {
            states.remove(ip);
        }
    }

    public synchronized void forget(String key) {
        states.remove(key);
    }
}
