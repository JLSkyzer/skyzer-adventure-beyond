package fr.eriniumgroup.skyzer.mail.relay;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Délai entre deux messages d'un même expéditeur à un même destinataire (logique pure, en mémoire). */
public final class SendThrottle {

    private record Pair(UUID from, UUID to) {}

    private final Map<Pair, Long> last = new HashMap<>();

    public boolean ready(UUID from, UUID to, long now, long delayMs) {
        Long at = last.get(new Pair(from, to));
        return at == null || now >= at + delayMs;
    }

    public void sent(UUID from, UUID to, long now) {
        last.put(new Pair(from, to), now);
    }
}
