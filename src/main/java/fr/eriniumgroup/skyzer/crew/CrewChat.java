package fr.eriniumgroup.skyzer.crew;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.chat.IgnoreService;
import fr.eriniumgroup.skyzer.essentials.sanction.MuteHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.ServerChatEvent;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Discussion d'Équipage : {@code /c <message>}, ou bascule pour y écrire sans commande. */
public final class CrewChat {

    /** Joueurs dont le chat part à leur Équipage ; oublié à la déconnexion. */
    private static final Set<UUID> TOGGLED = Collections.newSetFromMap(new ConcurrentHashMap<>());

    private CrewChat() {}

    public static boolean toggle(ServerPlayer p) {
        if (TOGGLED.remove(p.getUUID())) {
            return false;
        }
        TOGGLED.add(p.getUUID());
        return true;
    }

    static void forget(UUID player) {
        TOGGLED.remove(player);
    }

    static void clear() {
        TOGGLED.clear();
    }

    /** Après le mute (priorité plus basse) : un message déjà annulé n'arrive pas ici. */
    static void onChat(ServerChatEvent e) {
        ServerPlayer p = e.getPlayer();
        if (!TOGGLED.contains(p.getUUID())) {
            return;
        }
        if (CrewIndex.crewOf(p.getUUID()) == null) {
            TOGGLED.remove(p.getUUID());
            return;
        }
        e.setCanceled(true);
        String text = e.getRawText();
        p.server.execute(() -> deliver(p, text));
    }

    /** Vrai si le message est parti. */
    public static boolean send(ServerPlayer p, String text) {
        return !MuteHandler.deny(p) && deliver(p, text);
    }

    private static boolean deliver(ServerPlayer p, String text) {
        CrewService crews = CrewService.get(p.server);
        Crew crew = crews.of(p.getUUID()).orElse(null);
        String clean = text.strip();
        if (crew == null || clean.isEmpty()) {
            return false;
        }
        String name = p.getGameProfile().getName();
        // trace pour la modération, comme le chat public
        SkyzerBeyond.LOGGER.info("[Équipage {}] {}: {}", crew.tag(), name, clean);
        Component line = Component.literal("[" + crew.tag() + "] ").withStyle(s -> s.withColor(crew.crest().primaryRgb()))
                .append(Texts.tr("crew.chat", name, clean).withStyle(s -> s.withColor(crew.crest().primaryRgb())));
        IgnoreService ignores = IgnoreService.get(p.server);
        boolean staff = Perms.isStaff(p);
        for (ServerPlayer to : crews.online(crew)) {
            if (staff || !ignores.isIgnoring(to.getUUID(), p.getUUID())) {
                to.sendSystemMessage(line);
            }
        }
        return true;
    }
}
