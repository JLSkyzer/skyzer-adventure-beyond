package fr.eriniumgroup.skyzer.domain;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.util.Hidden;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Veille et Seuil : ce qui se passe quand quelqu'un entre (E5.6). */
public final class DomainWatch {

    private record Visitor(UUID domain, UUID player) {}

    private static final long QUIET = 5 * 60_000L;
    static final int VISITS_MAX = 50;
    private static final Map<Visitor, Long> LAST = new HashMap<>();

    private DomainWatch() {}

    public static void entered(ServerPlayer p, Domain d) {
        if (!d.welcome.isEmpty() && d.active(Upgrade.THRESHOLD) > 0) {
            p.sendSystemMessage(Component.literal(d.welcome).withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
        }
        int level = d.active(Upgrade.WATCH);
        if (level == 0 || Hidden.isHidden(p) || p.isSpectator() || DomainAccess.relation(d, p.getUUID()) != Relation.STRANGER
                || d.invited(p.getUUID(), DomainService.now())) {
            return;
        }
        long now = DomainService.now();
        Long before = LAST.put(new Visitor(d.id, p.getUUID()), now);
        if (before != null && now - before < QUIET) {
            LAST.put(new Visitor(d.id, p.getUUID()), before);
            return;
        }
        String name = p.getGameProfile().getName();
        for (ServerPlayer m : p.server.getPlayerList().getPlayers()) {
            Relation r = DomainAccess.relation(d, m.getUUID());
            if (r == Relation.OWNER || r == Relation.MEMBER) {
                m.displayClientMessage(Texts.tr("domain.notice.intruder", name).withStyle(ChatFormatting.GOLD), true);
            }
        }
        if (level >= 2) {
            d.visits.addFirst(new Domain.Visit(name, now));
            while (d.visits.size() > VISITS_MAX) {
                d.visits.removeLast();
            }
            DomainService.get(p.server).dirty();
        }
    }

    static void clear() {
        LAST.clear();
    }

    static void prune() {
        long now = DomainService.now();
        LAST.values().removeIf(t -> now - t >= QUIET);
    }
}
