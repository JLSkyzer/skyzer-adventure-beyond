package fr.eriniumgroup.skyzer.chronicles.book;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.chronicles.ChronicleRepository;
import fr.eriniumgroup.skyzer.chronicles.model.Chapter;
import fr.eriniumgroup.skyzer.chronicles.model.ChronicleDefinitions;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Le sommaire de toutes les quêtes, envoyé après l'ouverture d'une page, quelques chapitres par tick : la page se montre
 * sans l'attendre, et ni le serveur ni la connexion ne s'arrêtent dessus. Chaque chapitre est lu au moment de partir.
 */
public final class IndexFeed {

    /** Quêtes par tick et par joueur. */
    private static final int PER_TICK = 1_000;

    @FunctionalInterface
    public interface Source {
        /** Ajoute les lignes de ce chapitre, par identifiant de quête. */
        void fill(ServerPlayer p, ChronicleDefinitions defs, Chapter chapter, JsonObject into);
    }

    private final String screen, key;
    private final Source source;
    private final Map<UUID, Deque<String>> waiting = new LinkedHashMap<>();

    public IndexFeed(String screen, String key, Source source) {
        this.screen = screen;
        this.key = key;
        this.source = source;
    }

    /** (Re)commence l'envoi pour ce joueur ; son chapitre affiché part en premier. */
    public void start(ServerPlayer p, String viewing) {
        Deque<String> chapters = new ArrayDeque<>();
        for (Chapter c : ChronicleRepository.get().definitions().orderedChapters()) {
            if (c.id().equals(viewing)) {
                chapters.addFirst(c.id());
            } else {
                chapters.addLast(c.id());
            }
        }
        waiting.put(p.getUUID(), chapters);
    }

    public void forget(UUID player) {
        waiting.remove(player);
    }

    public void tick(MinecraftServer server) {
        if (waiting.isEmpty()) {
            return;
        }
        ChronicleDefinitions defs = ChronicleRepository.get().definitions();
        waiting.entrySet().removeIf(e -> {
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null || WebSessions.current(p).filter(screen::equals).isEmpty()) {
                return true;
            }
            JsonObject rows = new JsonObject();
            while (!e.getValue().isEmpty() && rows.size() < PER_TICK) {
                Chapter c = defs.chapters().get(e.getValue().poll());
                if (c != null) {
                    source.fill(p, defs, c, rows);
                }
            }
            if (rows.size() > 0) {
                JsonObject patch = new JsonObject();
                patch.add(key, rows);
                WebNet.patch(p, screen, patch);
            }
            return e.getValue().isEmpty();
        });
    }
}
