package fr.eriniumgroup.skyzer.chronicles.book;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.model.ChronicleIds;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraft.server.level.ServerPlayer;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * Onglets du livre hub (§10.2). Un système inscrit son onglet et enregistre l'ouvreur de son écran par
 * {@code WebActionRouter.registerOpen} ({@link #pageOpener} pour une page pure) ; tout état initial passe par
 * {@link #decorate} et tout écran à onglets déclare le préfixe {@code skyzer_beyond.book.tab.}.
 */
public final class BookTabs {

    private static final Map<String, BookTab> TABS = new ConcurrentHashMap<>();

    private BookTabs() {}

    public static void register(String id, String screen, int order) {
        if (!ChronicleIds.valid(id) || TABS.putIfAbsent(id, new BookTab(id, screen, order)) != null) {
            throw new IllegalArgumentException("onglet invalide ou déjà inscrit : " + id);
        }
    }

    public static List<BookTab> tabs() {
        return TABS.values().stream().sorted(Comparator.comparingInt(BookTab::order).thenComparing(BookTab::id)).toList();
    }

    public static void openTab(ServerPlayer p, String id) {
        BookTab tab = TABS.get(id);
        if (tab != null) {
            WebActionRouter.open(p, tab.screen(), new JsonObject());
        }
    }

    public static JsonObject decorate(ServerPlayer p, String screen, JsonObject init) {
        JsonArray list = new JsonArray();
        String active = "";
        for (BookTab t : tabs()) {
            JsonObject o = new JsonObject();
            o.addProperty("id", t.id());
            o.addProperty("screen", t.screen());
            o.addProperty("order", t.order());
            o.addProperty("labelKey", "skyzer_beyond.book.tab." + t.id());
            list.add(o);
            if (t.screen().equals(screen) && active.isEmpty()) {
                active = t.id();
            }
        }
        init.add("bookTabs", list);
        init.addProperty("activeTab", active);
        return init;
    }

    /** Ouvreur d'une page pure : la page demande ensuite son état par son action {@code init}. */
    public static BiConsumer<ServerPlayer, JsonObject> pageOpener(String screen) {
        return (p, payload) -> WebNet.open(p, screen, decorate(p, screen, new JsonObject()), null);
    }

    /** Au démarrage : tout onglet doit avoir un écran déclaré qui reçoit les libellés des onglets. */
    public static void verify() {
        for (BookTab t : tabs()) {
            if (!WebScreens.isDeclared(t.screen())) {
                SkyzerBeyond.LOGGER.error("[Chroniques] onglet {} : écran non déclaré {}", t.id(), t.screen());
            } else if (!coversLabel(t)) {
                SkyzerBeyond.LOGGER.error("[Chroniques] onglet {} : l'écran {} ne déclare pas skyzer_beyond.book.tab.",
                        t.id(), t.screen());
            }
        }
    }

    public static boolean coversLabel(BookTab t) {
        String key = "skyzer_beyond.book.tab." + t.id();
        return WebScreens.i18nPrefixes(t.screen()).stream().anyMatch(key::startsWith);
    }

    public static void unregisterForTest(String id) {
        TABS.remove(id);
    }
}
