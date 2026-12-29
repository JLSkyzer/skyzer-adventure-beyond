package fr.eriniumgroup.skyzer.exchange.trade;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Demandes d'échange en attente : destinataire, puis émetteur, et le tick d'expiration. */
final class TradeRequests {

    private final Map<UUID, Map<UUID, Long>> pending = new HashMap<>();

    /** @return faux si une demande de cet émetteur attend déjà. */
    boolean put(UUID target, UUID from, long now, long expiresAt) {
        Long old = pending.computeIfAbsent(target, k -> new HashMap<>()).put(from, expiresAt);
        return old == null || old < now;
    }

    /** Retire la demande ; vrai si elle existait et n'avait pas expiré. */
    boolean take(UUID target, UUID from, long now) {
        Map<UUID, Long> m = pending.get(target);
        Long until = m == null ? null : m.remove(from);
        return until != null && until >= now;
    }

    /** Émetteurs dont la demande à ce joueur attend encore. */
    List<UUID> waiting(UUID target, long now) {
        return pending.getOrDefault(target, Map.of()).entrySet().stream().filter(e -> e.getValue() >= now).map(Map.Entry::getKey).toList();
    }

    void forget(UUID player) {
        pending.remove(player);
        pending.values().forEach(m -> m.remove(player));
    }
}
