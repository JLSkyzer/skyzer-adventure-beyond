package fr.eriniumgroup.skyzer.web;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.web.packet.C2SWebAction;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * Routeur des actions de page : toute demande est validée (écran déclaré, action valide, taille, débit, session
 * ouverte) avant d'atteindre un gestionnaire. Un refus est journalisé en debug, jamais une exclusion du joueur.
 */
public final class WebActionRouter {

    /** Action réservée : le joueur ferme l'écran. */
    public static final String KIT_CLOSE = "kit:close";
    /** Action réservée : le joueur demande l'ouverture d'un écran (livre par une touche, bouton d'un autre écran). */
    public static final String KIT_OPEN = "kit:open";

    private static final Map<String, WebActionHandler> HANDLERS = new ConcurrentHashMap<>();
    private static final Map<String, BiConsumer<ServerPlayer, JsonObject>> OPENERS = new ConcurrentHashMap<>();
    private static final RateLimiter LIMITER = new RateLimiter(20, System::currentTimeMillis);

    private WebActionRouter() {}

    public static void register(String screen, String action, WebActionHandler handler) {
        if (!WebProtocol.validScreen(screen) || !WebProtocol.validAction(action)) {
            throw new IllegalArgumentException("écran ou action invalide : " + screen + "/" + action);
        }
        if (action.startsWith("kit:")) {
            throw new IllegalArgumentException("action réservée au kit : " + action);
        }
        if (HANDLERS.putIfAbsent(screen + "/" + action, handler) != null) {
            throw new IllegalStateException("action déjà enregistrée : " + screen + "/" + action);
        }
    }

    public static void registerOpen(String screen, BiConsumer<ServerPlayer, JsonObject> opener) {
        if (!WebProtocol.validScreen(screen)) {
            throw new IllegalArgumentException("écran invalide : " + screen);
        }
        if (OPENERS.putIfAbsent(screen, opener) != null) {
            throw new IllegalStateException("ouvreur déjà enregistré : " + screen);
        }
    }

    /** Ouvre un écran par son ouvreur, depuis le serveur ; faux s'il n'en a pas. */
    public static boolean open(ServerPlayer p, String screen, JsonObject payload) {
        BiConsumer<ServerPlayer, JsonObject> opener = OPENERS.get(screen);
        if (opener == null) {
            return false;
        }
        opener.accept(p, payload);
        return true;
    }

    /** {@code kit:open} vise l'écran nommé par la charge utile (bouton d'un autre écran), sinon l'écran émetteur. */
    private static String openTarget(String sender, JsonObject payload) {
        if (payload.get("screen") instanceof com.google.gson.JsonPrimitive s && s.isString()
                && WebProtocol.validScreen(s.getAsString())) {
            return s.getAsString();
        }
        return sender;
    }

    public static void dispatch(ServerPlayer p, C2SWebAction m) {
        if (!WebProtocol.validScreen(m.screen()) || !WebProtocol.validAction(m.action()) || !WebScreens.isDeclared(m.screen())) {
            refuse(p, m, "écran ou action invalide");
            return;
        }
        if (!LIMITER.tryAcquire(p.getUUID())) {
            refuse(p, m, "débit dépassé");
            return;
        }
        Optional<JsonObject> payload = WebProtocol.parseObject(m.json().isEmpty() ? "{}" : m.json(), WebProtocol.MAX_ACTION_CHARS);
        if (payload.isEmpty()) {
            refuse(p, m, "JSON invalide ou trop long");
            return;
        }
        String action = m.action();
        if (action.equals(KIT_OPEN)) {
            BiConsumer<ServerPlayer, JsonObject> opener = OPENERS.get(openTarget(m.screen(), payload.get()));
            if (opener == null) {
                refuse(p, m, "aucun ouvreur");
                return;
            }
            run(p, m, () -> opener.accept(p, payload.get()));
            return;
        }
        if (!WebSessions.current(p).filter(m.screen()::equals).isPresent()) {
            refuse(p, m, "écran non ouvert par ce joueur");
            return;
        }
        if (action.equals(KIT_CLOSE)) {
            WebSessions.close(p, m.screen());
            return;
        }
        WebActionHandler h = HANDLERS.get(m.screen() + "/" + action);
        if (h == null) {
            refuse(p, m, "action inconnue");
            return;
        }
        run(p, m, () -> h.handle(p, payload.get()));
    }

    private static void run(ServerPlayer p, C2SWebAction m, Runnable r) {
        try {
            r.run();
        } catch (RuntimeException e) {
            SkyzerBeyond.LOGGER.warn("[web] action {}/{} de {} en erreur", m.screen(), m.action(), p.getGameProfile().getName(), e);
        }
    }

    private static void refuse(ServerPlayer p, C2SWebAction m, String why) {
        SkyzerBeyond.LOGGER.debug("[web] action refusée ({}) : {}/{} de {}", why, m.screen(), m.action(), p.getGameProfile().getName());
    }

    /** Pour les tests : remet le routeur à zéro. */
    public static void resetForTests() {
        HANDLERS.clear();
        OPENERS.clear();
    }
}
