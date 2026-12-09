package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.client.web.mcef.McefWebView;
import fr.eriniumgroup.skyzer.client.web.mcef.OpenTimings;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebClientConfig;
import fr.eriniumgroup.skyzer.web.WebJsonMergePatch;
import fr.eriniumgroup.skyzer.web.WebProtocol;
import fr.eriniumgroup.skyzer.web.WebSetup;
import fr.eriniumgroup.skyzer.web.packet.C2SWebAction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/**
 * Hôte de page partagé par {@link WebScreen} et {@code HybridWebScreen} : crée la vue, mène le protocole
 * {@code Kit._init / _state / _patch / _layout} et relaie les actions de la page vers le serveur.
 *
 * <p>Ordre : la page signale {@code kit:ready} ; l'hôte envoie alors {@code Kit._init} puis {@code Kit._layout} puis
 * l'état en attente. Un état ou un patch reçu avant {@code ready} est fusionné dans l'état en attente : la page ne
 * reçoit qu'un seul {@code Kit._state} complet.
 */
public final class WebPageHost {

    /** Ce que l'hôte demande à son écran. */
    public interface Owner {
        /** Message de page autre que les actions réservées {@code kit:*}. */
        void onPageMessage(String action, JsonObject payload);

        /** Le navigateur ne sert pas : l'écran passe au message natif. */
        void onFailure(WebFailure failure);

        /** La page demande la fermeture ({@code kit:close}). */
        void onPageClose();
    }

    /** Délai du signal {@code kit:ready}, en ticks de client. */
    public static final int READY_TICKS = 100;
    private static final Logger LOG = LogManager.getLogger("skyzer-web");

    private final String screen;
    private final JsonObject init;
    @Nullable
    private final BlockPos pos;
    private final Owner owner;

    private WebView view;
    private boolean ready;
    private boolean closed;
    private boolean failed;
    private boolean timed;
    private boolean pageFocused;
    private int ticks;
    private JsonElement state;          // état local complet, tenu à jour par les patches
    private boolean stateReceived;
    private JsonObject layout;
    private double scale = 1.0;
    private boolean local;

    public WebPageHost(String screen, JsonObject init, @Nullable BlockPos pos, Owner owner) {
        this.screen = screen;
        this.init = init;
        this.pos = pos;
        this.owner = owner;
        if (init != null && init.size() > 0) {
            this.state = init; // l'état initial envoyé à l'ouverture est le premier état de la page
            this.stateReceived = true;
        }
    }

    /** Écran sans serveur (réglages, accueil) : aucune action ni fermeture n'est envoyée. */
    public void local(boolean local) {
        this.local = local;
    }

    /** Crée la vue à la taille donnée (pixels réels) ; sans navigateur, prévient l'écran. */
    public void open(int pixelW, int pixelH, double scale) {
        this.scale = scale;
        WebFailure f = WebClientConfig.ENABLED.get() ? WebAvailability.failure() : WebFailure.ABSENT;
        if (f != null) {
            fail(f);
            return;
        }
        OpenTimings.begin(screen);
        try {
            view = McefWebView.create(WebPages.page(screen), this::onPageMessage, this::fail);
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("[web] navigateur non créé pour {}", screen, e);
            fail(WebFailure.CREATE_FAILED);
            return;
        }
        view.setScale(scale);
        view.resize(pixelW, pixelH);
        view.focus(true);
    }

    public void resize(int pixelW, int pixelH, double scale) {
        this.scale = scale;
        if (view != null) {
            view.resize(pixelW, pixelH);
            view.setScale(scale);
        }
    }

    private void fail(WebFailure f) {
        if (closed || failed) {
            return;
        }
        failed = true;
        if (view != null) {
            view.close();
            view = null;
        }
        owner.onFailure(f);
    }

    public void tick() {
        if (view != null && !ready && !failed && ++ticks >= READY_TICKS) {
            fail(WebFailure.NO_READY);
        }
    }

    // ---------------------------------------------------------------- page -> jeu

    private void onPageMessage(JsonObject message) {
        if (closed || failed) {
            return;
        }
        String action = message.get("a").getAsString();
        JsonObject payload = message.has("p") ? message.getAsJsonObject("p") : new JsonObject();
        switch (action) {
            case "kit:ready" -> onReady();
            case "kit:focus" -> pageFocused = payload.has("on") && payload.get("on").getAsBoolean();
            case "kit:close" -> owner.onPageClose();
            case "kit:open" -> sendToServer("kit:open", payload);
            case "kit:log" -> {
                String msg = payload.has("msg") ? payload.get("msg").getAsString() : "";
                LOG.info("[web] page {} : {}", screen, msg.length() > 512 ? msg.substring(0, 512) : msg);
            }
            case "kit:timing" -> LOG.debug("[web] timing {} {}", screen, payload);
            default -> owner.onPageMessage(action, payload);
        }
    }

    /** Envoie une action au serveur, validée comme le fera le routeur (taille, noms). */
    public void sendToServer(String action, JsonObject payload) {
        if (local || Minecraft.getInstance().getConnection() == null) {
            return;
        }
        String json = payload.toString();
        if (!WebProtocol.validAction(action) || json.length() > WebProtocol.MAX_ACTION_CHARS) {
            LOG.warn("[web] action {}/{} non envoyée (nom ou taille)", screen, action);
            return;
        }
        WebSetup.PACKETS.sendToServer(new C2SWebAction(screen, action, json));
    }

    // ---------------------------------------------------------------- jeu -> page

    private void onReady() {
        if (ready) {
            return;
        }
        ready = true;
        JsonObject args = new JsonObject();
        args.addProperty("screen", screen);
        args.addProperty("lang", Minecraft.getInstance().getLanguageManager().getSelected());
        args.add("i18n", WebI18n.select(screen));
        args.add("init", WebStateResolver.resolveForClient(init));
        if (pos != null) {
            JsonObject p = new JsonObject();
            p.addProperty("x", pos.getX());
            p.addProperty("y", pos.getY());
            p.addProperty("z", pos.getZ());
            args.add("pos", p);
        } else {
            args.add("pos", com.google.gson.JsonNull.INSTANCE);
        }
        call("Kit._init", args);
        if (layout != null) {
            call("Kit._layout", layout);
        }
        if (stateReceived) {
            call("Kit._state", WebStateResolver.resolveForClient(state));
        }
    }

    /** État complet reçu du serveur. */
    public void state(JsonObject s) {
        state = s;
        stateReceived = true;
        if (ready) {
            call("Kit._state", WebStateResolver.resolveForClient(s));
        }
    }

    /** Différence reçue du serveur : fusionnée dans l'état local ; avant {@code ready}, un seul état complet suivra. */
    public void patch(JsonObject patch) {
        state = WebJsonMergePatch.apply(state == null ? new JsonObject() : state, patch);
        stateReceived = true;
        if (ready) {
            call("Kit._patch", WebStateResolver.resolveForClient(patch));
        }
    }

    public void layout(JsonObject l) {
        layout = l;
        if (ready) {
            call("Kit._layout", l);
        }
    }

    private void call(String function, JsonElement arg) {
        if (view != null && !closed) {
            view.run(WebScript.call(function, arg));
        }
    }

    // ---------------------------------------------------------------- dessin et entrées

    public boolean painted() {
        return view != null && view.painted();
    }

    public boolean pageFocused() {
        return pageFocused;
    }

    public boolean hasView() {
        return view != null;
    }

    /** Dessine la page ; tant qu'elle n'a pas peint, {@code background} fournit un fond natif. */
    public void draw(GuiGraphics g, int x, int y, int w, int h, Consumer<GuiGraphics> background) {
        if (view != null && view.painted()) {
            if (!timed && ready) {
                timed = true;
                OpenTimings.visible(screen);
            }
            view.draw(g, x, y, w, h);
        } else {
            background.accept(g);
        }
    }

    public void mouseMove(int px, int py) {
        if (view != null) {
            view.mouseMove(px, py);
        }
    }

    public void mousePress(int px, int py, int button) {
        if (view != null) {
            view.mousePress(px, py, button);
        }
    }

    public void mouseRelease(int px, int py, int button) {
        if (view != null) {
            view.mouseRelease(px, py, button);
        }
    }

    public void mouseWheel(int px, int py, double delta) {
        if (view != null) {
            view.mouseWheel(px, py, delta);
        }
    }

    public void keyPress(int key, int scan, int mods) {
        if (view != null) {
            view.keyPress(key, scan, mods);
        }
    }

    public void keyRelease(int key, int scan, int mods) {
        if (view != null) {
            view.keyRelease(key, scan, mods);
        }
    }

    public void charTyped(char c, int mods) {
        if (view != null) {
            view.charTyped(c, mods);
        }
    }

    /** Ferme la vue et prévient le serveur une fois (seulement connecté : l'accueil n'a pas de serveur). */
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        if (view != null) {
            view.close();
            view = null;
        }
        if (!local && Minecraft.getInstance().getConnection() != null) {
            WebSetup.PACKETS.sendToServer(new C2SWebAction(screen, WebActionRouter.KIT_CLOSE, "{}"));
        }
    }
}
