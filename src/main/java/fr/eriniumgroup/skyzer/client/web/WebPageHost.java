package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.client.web.mcef.McefWebView;
import fr.eriniumgroup.skyzer.client.web.mcef.OpenTimings;
import fr.eriniumgroup.skyzer.screens.ScreensClientConfig;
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
import org.lwjgl.glfw.GLFW;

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

        /** La page a posé ses cases : {@code {zone: [x, y]}} en pixels de page. */
        default void onSlots(JsonObject at) {}

        /** Clic là où la page ne montre que le jeu. */
        default void onOutside(int button) {}
    }

    /** Délai du signal {@code kit:ready}, en ticks de client. */
    public static final int READY_TICKS = 100;
    private static final int UNSEEN_TICKS = 40;
    private static final long WARNED_MS = 4000;
    public static final double MAX_SCALE = 1.25;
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
    /** Page dans le cadre commun (docs/INTERFACES.md). */
    private boolean framed;
    /** Page qui dit elle-même quand son contenu est en place. */
    private boolean waited;
    private boolean shown;
    private boolean lookingUp;
    /** La page garde un texte commencé, et quand on a prévenu qu'il serait perdu. */
    private boolean draft;
    private long warnedAt = -WARNED_MS;
    private int unseen;
    private net.minecraft.world.item.ItemStack hover = net.minecraft.world.item.ItemStack.EMPTY;
    @Nullable private final JsonObject menuCard = WebOrigin.take();
    private static String purse = "";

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
            LOG.warn("[web] browser not created for {}", screen, e);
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
        if (waited && !shown && ++unseen > UNSEEN_TICKS) {
            shown = true; // page fautive : la montrer quand même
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
            case "kit:ready" -> {
                framed = payload.has("frame") && payload.get("frame").getAsBoolean();
                waited = framed || payload.has("later") && payload.get("later").getAsBoolean();
                onReady();
            }
            case "kit:shown" -> shown = true;
            case "kit:slots" -> owner.onSlots(payload.getAsJsonObject("at"));
            case "kit:item" -> hover = ItemIcons.stack(payload.get("icon").getAsString());
            case "kit:click" -> Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
            case "kit:outside" -> owner.onOutside(payload.has("button") ? payload.get("button").getAsInt() : 0);
            case "kit:focus" -> pageFocused = payload.has("on") && payload.get("on").getAsBoolean();
            case "kit:draft" -> draft = payload.has("on") && payload.get("on").getAsBoolean();
            case "kit:close" -> owner.onPageClose();
            case "kit:recipe" -> Minecraft.getInstance().tell(() -> recipe(ItemIcons.stack(payload.get("icon").getAsString())));
            case "kit:wiki" -> Minecraft.getInstance().tell(() -> Minecraft.getInstance().setScreen(
                    new fr.eriniumgroup.skyzer.client.screens.wiki.WikiScreen(payload.get("page").getAsString(), screen)));
            case "kit:tags" -> {
                String text = payload.get("q").getAsString();
                Minecraft.getInstance().tell(() -> tags(text));
            }
            case "kit:open" -> sendToServer("kit:open", payload);
            case "kit:log" -> {
                String msg = payload.has("msg") ? payload.get("msg").getAsString() : "";
                LOG.info("[web] page {}: {}", screen, msg.length() > 512 ? msg.substring(0, 512) : msg);
            }
            case "kit:error" -> {
                String msg = payload.has("msg") ? payload.get("msg").getAsString() : "";
                LOG.warn("[web] page {} failed: {}", screen, msg.length() > 600 ? msg.substring(0, 600) : msg);
            }
            case "kit:timing" -> LOG.debug("[web] timing {} {}", screen, payload);
            default -> owner.onPageMessage(action, payload);
        }
    }

    /** Objets dont un groupe contient ce texte : le client connaît les groupes, inutile de les envoyer avec chaque stock. */
    private void tags(String text) {
        String q = text.length() > 64 ? "" : text.toLowerCase(java.util.Locale.ROOT).trim();
        JsonObject ids = new JsonObject(), found = new JsonObject(), patch = new JsonObject();
        if (!q.isEmpty() && Minecraft.getInstance().level != null) {
            net.minecraft.core.registries.BuiltInRegistries.ITEM.getTags().filter(t -> t.getFirst().location().toString().contains(q)).flatMap(t -> t.getSecond().stream())
                    .forEach(i -> i.unwrapKey().ifPresent(k -> ids.addProperty(k.location().toString(), 1)));
        }
        found.addProperty("q", text);
        found.addProperty("ids", String.join(" ", ids.keySet()));
        patch.add("tagged", found);
        patch(patch);
    }

    /** Envoie une action au serveur, validée comme le fera le routeur (taille, noms). */
    public void sendToServer(String action, JsonObject payload) {
        if (local || Minecraft.getInstance().getConnection() == null) {
            return;
        }
        String json = payload.toString();
        if (!WebProtocol.validAction(action) || json.length() > WebProtocol.MAX_ACTION_CHARS) {
            LOG.warn("[web] action {}/{} not sent (name or size)", screen, action);
            return;
        }
        WebSetup.PACKETS.sendToServer(new C2SWebAction(screen, action, json));
    }

    // ---------------------------------------------------------------- jeu -> page

    private void onReady() {
        if (ready) { // rechargée par « Réessayer » : elle repart de zéro
            pageFocused = draft = shown = false;
            unseen = 0;
            hover = net.minecraft.world.item.ItemStack.EMPTY;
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
        if (menuCard != null) {
            args.addProperty("from", "menu");
            args.add("fly", menuCard.has("w") ? menuCard : com.google.gson.JsonNull.INSTANCE);
        }
        args.add("me", me());
        args.addProperty("calm", !ScreensClientConfig.get(ScreensClientConfig.PAGE_ANIMATIONS));
        call("Kit._init", args);
        if (layout != null) {
            call("Kit._layout", layout);
        }
        if (stateReceived) {
            call("Kit._state", WebStateResolver.resolveForClient(state));
        }
    }

    private static JsonObject me() {
        Minecraft mc = Minecraft.getInstance();
        JsonObject o = new JsonObject();
        o.addProperty("name", mc.getUser().getName());
        o.addProperty("face", WebPages.avatarUrl(mc.player == null ? mc.getUser().getGameProfile().getId() : mc.player.getUUID()));
        o.addProperty("purse", mc.player == null ? "" : purse);
        return o;
    }

    /** Le serveur n'a pas fait ce que la page demandait. */
    void refused(String why) {
        if (ready && framed) {
            call("Kit._no", new com.google.gson.JsonPrimitive(why));
        }
    }

    /**
     * Échap (ou la touche d'inventaire) : quitte d'abord le champ, prévient ensuite une fois qu'un brouillon sera perdu.
     * Vrai : l'écran reste ouvert.
     */
    public boolean escape() {
        if (!framed || !visible()) {
            return false;
        }
        if (pageFocused) {
            pageFocused = false;
            call("Kit._leave", new JsonObject());
            return true;
        }
        long now = net.minecraft.Util.getMillis();
        if (draft && now - warnedAt > WARNED_MS) {
            warnedAt = now;
            call("Kit._warn", new JsonObject());
            return true;
        }
        return false;
    }

    /** Bourse reçue du serveur : retenue pour les pages suivantes, montrée par celle-ci. */
    static void purse(String text, @Nullable WebPageHost open) {
        purse = text;
        if (open != null && open.ready && open.framed) {
            open.call("Kit._me", me());
        }
    }

    /** Carte du menu Échap d'où vient la page, {@code null} si elle vient du jeu. */
    @Nullable
    JsonObject menuCard() {
        return menuCard;
    }

    public boolean framed() {
        return framed;
    }

    /** Une page en jeu occupe la fenêtre : ni barre d'objets ni cœurs dessous. */
    public static boolean coversHud() {
        return Minecraft.getInstance().screen instanceof WebStateScreen s && (s.host().framed && s.host().visible() || WebHandover.holding());
    }

    /** Objet de la page sous la souris. */
    public net.minecraft.world.item.ItemStack hover() {
        return hover;
    }

    /** Agrandissement commun à toutes les pages en jeu : la même composition de 960 × 540 partout. */
    public static double pageScale() {
        var w = Minecraft.getInstance().getWindow();
        return Math.max(0.5, Math.min(w.getWidth() / 960.0, w.getHeight() / 540.0)) * userScale();
    }

    /** Réglage du joueur ; au-delà, les colonnes des pages n'ont plus la place de leur texte. */
    static double userScale() {
        return Math.min(MAX_SCALE, WebClientConfig.SCALE.get());
    }

    /** Touche de recettes ou d'usages de JEI au-dessus d'un objet de la page. */
    boolean lookUp(int key, int scan) {
        if (hover.isEmpty() || !net.minecraftforge.fml.ModList.get().isLoaded("jei")) {
            return false;
        }
        lookingUp = true;
        try {
            return fr.eriniumgroup.skyzer.client.compat.jei.MachineRecipes.lookUp(hover, key, scan);
        } finally {
            lookingUp = false;
        }
    }

    /** Clic sur un objet demandé par la page : ses recettes, si JEI est là. */
    private void recipe(net.minecraft.world.item.ItemStack stack) {
        if (closed || !net.minecraftforge.fml.ModList.get().isLoaded("jei")) {
            return;
        }
        lookingUp = true;
        try {
            fr.eriniumgroup.skyzer.client.compat.jei.MachineRecipes.show(stack);
        } finally {
            lookingUp = false;
        }
    }

    /** JEI est en train de prendre l'écran : la page l'attend. */
    boolean lookingUp() {
        return lookingUp;
    }

    /** Infobulle du jeu pour l'objet de la page sous la souris. */
    void drawTooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (!hover.isEmpty()) {
            g.renderTooltip(Minecraft.getInstance().font, hover, mouseX, mouseY);
        }
    }

    /** État complet reçu du serveur. */
    public void state(JsonObject s) {
        if (ready) {
            call("Kit._state", WebStateResolver.resolveForClient(s)); // la page garde de son côté ce qui n'est pas renvoyé
        }
        WebJsonMergePatch.keep(state instanceof JsonObject old ? old : new JsonObject(), s);
        state = s;
        stateReceived = true;
    }

    /** Différence reçue du serveur : fusionnée dans l'état local ; avant {@code ready}, un seul état complet suivra. */
    public void patch(JsonObject patch) {
        if (!(state instanceof JsonObject)) {
            state = new JsonObject();
        }
        WebJsonMergePatch.into((JsonObject) state, patch);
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

    /** Vrai quand la page se montre : une image peinte, et pour le cadre commun son contenu en place. */
    public boolean visible() {
        return view != null && view.painted() && ready && (!waited || shown);
    }

    public boolean pageFocused() {
        return pageFocused;
    }

    public boolean hasView() {
        return view != null;
    }

    /** Dessine la page ; tant qu'elle n'a pas peint, {@code background} fournit un fond natif. */
    public void draw(GuiGraphics g, int x, int y, int w, int h, Consumer<GuiGraphics> background) {
        if (visible()) {
            WebHandover.release();
            if (!timed && ready) {
                timed = true;
                OpenTimings.visible(screen);
            }
            view.draw(g, x, y, w, h);
        } else if (!WebHandover.draw(g, x, y, w, h)) {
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

    /** Raccourcis du navigateur (recharger, imprimer, page précédente, zoom) : la page ne reçoit que l'édition de texte. */
    static boolean browserShortcut(int key, int mods) {
        boolean ctrl = (mods & GLFW.GLFW_MOD_CONTROL) != 0, alt = (mods & GLFW.GLFW_MOD_ALT) != 0;
        if (key >= GLFW.GLFW_KEY_F1 && key <= GLFW.GLFW_KEY_F25) {
            return true;
        }
        if (ctrl == alt) { // ni l'un ni l'autre, ou AltGr
            return false;
        }
        if (alt) {
            return key != GLFW.GLFW_KEY_LEFT_ALT && key != GLFW.GLFW_KEY_RIGHT_ALT;
        }
        return switch (key) {
            case GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_RIGHT_CONTROL, GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_C, GLFW.GLFW_KEY_V, GLFW.GLFW_KEY_X,
                 GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_Y, GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_HOME,
                 GLFW.GLFW_KEY_END, GLFW.GLFW_KEY_BACKSPACE, GLFW.GLFW_KEY_DELETE, GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT -> false;
            default -> true;
        };
    }

    public void keyPress(int key, int scan, int mods) {
        if (view != null && !browserShortcut(key, mods)) {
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
            if (view.painted()) {
                WebHandover.hold(view);
            } else {
                view.close();
            }
            view = null;
        }
        if (!local && Minecraft.getInstance().getConnection() != null) {
            WebSetup.PACKETS.sendToServer(new C2SWebAction(screen, WebActionRouter.KIT_CLOSE, "{}"));
        }
    }
}
