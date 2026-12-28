package fr.eriniumgroup.skyzer.crew;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.chat.IgnoreService;
import fr.eriniumgroup.skyzer.essentials.sanction.MuteHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.ServerChatEvent;

import fr.eriniumgroup.skyzer.crew.web.CrewScreen;
import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Discussion d'Équipage : {@code /c <message>}, ou bascule pour y écrire sans commande. */
public final class CrewChat {

    /** Joueurs dont le chat part à leur Équipage ; oublié à la déconnexion. */
    private static final Set<UUID> TOGGLED = Collections.newSetFromMap(new ConcurrentHashMap<>());

    /** Dernières lignes de chaque Équipage, pour son écran ; perdues à l'arrêt. {@code from} : sigle, si elle vient de l'alliance. */
    public record Line(long time, UUID author, String who, String text, @Nullable String from) {}

    private static final int KEPT = 40;
    private static final Map<UUID, Deque<Line>> RECENT = new ConcurrentHashMap<>();

    private CrewChat() {}

    /** Les plus récentes d'abord, sans celles des joueurs que celui-ci ignore. */
    public static List<Line> recent(ServerPlayer p, UUID crew) {
        IgnoreService ignores = IgnoreService.get(p.server);
        return RECENT.getOrDefault(crew, new ArrayDeque<>()).stream().filter(l -> !ignores.isIgnoring(p.getUUID(), l.author())).toList();
    }

    static void forgetCrew(UUID crew) {
        RECENT.remove(crew);
    }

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
        RECENT.clear();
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
        p.server.execute(() -> deliver(p, text, false));
    }

    /** Vrai si le message est parti. */
    public static boolean send(ServerPlayer p, String text) {
        return !MuteHandler.deny(p) && deliver(p, text, false);
    }

    /** À son Équipage et à tous ses alliés. */
    public static boolean sendAllies(ServerPlayer p, String text) {
        return !MuteHandler.deny(p) && deliver(p, text, true);
    }

    private static boolean deliver(ServerPlayer p, String text, boolean allies) {
        CrewService crews = CrewService.get(p.server);
        Crew crew = crews.of(p.getUUID()).orElse(null);
        String clean = text.strip();
        if (crew == null || clean.isEmpty()) {
            return false;
        }
        String name = p.getGameProfile().getName();
        // trace pour la modération, comme le chat public
        SkyzerBeyond.LOGGER.info("[{} {}] {}: {}", allies ? "Alliance" : "Crew", crew.tag(), name, clean);
        Component line = (allies ? Texts.tr("crew.chat_allies", crew.tag()) : Component.literal("[" + crew.tag() + "] ")).withStyle(s -> s.withColor(crew.crest().textColor()))
                .append(Texts.tr("crew.chat", name, clean).withStyle(s -> s.withColor(crew.crest().textColor())));
        IgnoreService ignores = IgnoreService.get(p.server);
        boolean staff = Perms.isStaff(p);
        List<Crew> heard = new ArrayList<>(List.of(crew));
        if (allies) {
            crew.allies().forEach(id -> crews.byId(id).ifPresent(heard::add));
        }
        for (Crew c : heard) {
            Deque<Line> kept = RECENT.computeIfAbsent(c.id(), k -> new ArrayDeque<>());
            kept.addFirst(new Line(CrewService.now(), p.getUUID(), name, clean, allies ? crew.tag() : null));
            while (kept.size() > KEPT) {
                kept.removeLast();
            }
            for (ServerPlayer to : crews.online(c)) {
                if (staff || !ignores.isIgnoring(to.getUUID(), p.getUUID())) {
                    to.sendSystemMessage(line);
                }
            }
            CrewScreen.refresh(p.server, c);
        }
        return true;
    }
}
