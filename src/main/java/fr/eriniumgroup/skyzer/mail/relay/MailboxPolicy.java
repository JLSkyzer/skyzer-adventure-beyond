package fr.eriniumgroup.skyzer.mail.relay;

import fr.eriniumgroup.skyzer.mail.MailKind;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Capacité d'une boîte (logique pure). Elle borne les messages de joueurs ; les livraisons du système sont toujours
 * acceptées, un objet ne pouvant être refusé sans disparaître.
 */
public final class MailboxPolicy {

    private MailboxPolicy() {}

    public record Entry(UUID id, MailKind kind, boolean hasContent, boolean read, long createdAt) {}

    public static boolean acceptsPlayerMessage(List<Entry> box, int capacity) {
        return box.size() < capacity;
    }

    private static boolean removable(Entry e) {
        return !e.hasContent() && e.read()
                && (e.kind() == MailKind.SALE_NOTICE || e.kind() == MailKind.SYSTEM || e.kind() == MailKind.MESSAGE);
    }

    /** Avis lus sans contenu à retirer pour revenir à la capacité, les plus anciens d'abord. */
    public static List<UUID> pruneForCapacity(List<Entry> box, int capacity) {
        int excess = box.size() - capacity;
        List<UUID> out = new ArrayList<>();
        if (excess <= 0) {
            return out;
        }
        box.stream().filter(MailboxPolicy::removable).sorted(Comparator.comparingLong(Entry::createdAt))
                .limit(excess).forEach(e -> out.add(e.id()));
        return out;
    }
}
