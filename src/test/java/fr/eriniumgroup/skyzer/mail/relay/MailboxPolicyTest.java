package fr.eriniumgroup.skyzer.mail.relay;

import fr.eriniumgroup.skyzer.mail.MailKind;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MailboxPolicyTest {

    private static MailboxPolicy.Entry entry(MailKind kind, boolean content, boolean read, long at) {
        return new MailboxPolicy.Entry(UUID.randomUUID(), kind, content, read, at);
    }

    @Test
    void capaciteDesMessages() {
        List<MailboxPolicy.Entry> box = List.of(entry(MailKind.MESSAGE, false, false, 1));
        assertTrue(MailboxPolicy.acceptsPlayerMessage(box, 2));
        assertFalse(MailboxPolicy.acceptsPlayerMessage(box, 1));
    }

    @Test
    void nettoieLesAvisLusLesPlusAnciensSeulement() {
        var oldNotice = entry(MailKind.SALE_NOTICE, false, true, 1);
        var recentNotice = entry(MailKind.SYSTEM, false, true, 5);
        var unread = entry(MailKind.SYSTEM, false, false, 0);
        var withContent = entry(MailKind.SYSTEM, true, true, 0);
        var delivery = entry(MailKind.DELIVERY, false, true, 0);
        var box = List.of(recentNotice, unread, withContent, delivery, oldNotice);
        assertEquals(List.of(oldNotice.id()), MailboxPolicy.pruneForCapacity(box, 4));
        assertEquals(List.of(oldNotice.id(), recentNotice.id()), MailboxPolicy.pruneForCapacity(box, 1));
        assertEquals(List.of(), MailboxPolicy.pruneForCapacity(box, 10));
    }
}
