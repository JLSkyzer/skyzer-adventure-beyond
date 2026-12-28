package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.web.WebClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;

/**
 * Écran plein cadre qui montre une page du mod (§14 bis). L'état vient du serveur ({@link #onState},
 * {@link #onPatch}) ; une action de la page part au serveur, qui décide. Sans navigateur, ou si la page ne répond pas
 * en {@value WebPageHost#READY_TICKS} ticks, l'écran passe au message natif {@link WebUnavailableScreen}. Le jeu n'est
 * jamais mis en pause. Aucune page ne tourne écran fermé : la vue est fermée à {@link #removed()}.
 *
 * <p>Points d'extension (accueil M10, réglages) : {@link #onPageMessage}, {@link #pagePainted},
 * {@link #drawUnpaintedBackground}.
 */
public abstract class WebScreen extends Screen implements WebStateScreen, WebPageHost.Owner {

    private final String screenId;
    private final WebPageHost host;

    protected WebScreen(String screenId, JsonObject init, @Nullable BlockPos pos) {
        super(Component.empty());
        this.screenId = screenId;
        this.host = new WebPageHost(screenId, init, pos, this);
    }

    @Override
    public String screenId() {
        return screenId;
    }

    @Override
    public final WebPageHost host() {
        return host;
    }

    /** Échelle de la page : échelle d'interface de Minecraft x réglage client (D6). */
    protected double pageScale() {
        return minecraft.getWindow().getGuiScale() * WebClientConfig.SCALE.get();
    }

    private boolean opened;

    @Override
    protected void init() {
        WebCovered.back(this);
        int pw = minecraft.getWindow().getWidth();
        int ph = minecraft.getWindow().getHeight();
        if (!opened) {
            opened = true;
            host.open(pw, ph, pageScale());
        } else {
            host.resize(pw, ph, pageScale());
        }
        host.layout(layoutJson());
    }

    private JsonObject layoutJson() {
        JsonObject gui = new JsonObject();
        gui.addProperty("w", width);
        gui.addProperty("h", height);
        JsonObject o = new JsonObject();
        o.add("gui", gui);
        o.add("panel", com.google.gson.JsonNull.INSTANCE);
        o.add("zones", new com.google.gson.JsonArray());
        return o;
    }

    @Override
    public void onState(JsonObject state) {
        host.state(state);
    }

    @Override
    public void onPatch(JsonObject patch) {
        host.patch(patch);
    }

    /** Envoie une action au serveur (une demande, jamais une décision). */
    protected final void send(String action, JsonObject payload) {
        host.sendToServer(action, payload);
    }

    @Override
    public void onPageMessage(String action, JsonObject payload) {
        send(action, payload);
    }

    @Override
    public void onFailure(WebFailure failure) {
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            if (mc.screen == this) {
                mc.setScreen(new WebUnavailableScreen(null, failure, null));
            }
        });
    }

    @Override
    public void onPageClose() {
        Minecraft.getInstance().tell(this::onClose);
    }

    /** Vrai après la première image de la page. */
    protected boolean pagePainted() {
        return host.painted();
    }

    /** Dessiné tant que la page n'a pas peint : fond natif {@code #0d1117} à 92 %. */
    protected void drawUnpaintedBackground(GuiGraphics g) {
        g.fill(0, 0, width, height, 0xEB0D1117);
    }

    @Override
    public void tick() {
        super.tick();
        host.tick();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        host.draw(g, 0, 0, width, height, this::drawUnpaintedBackground);
        super.render(g, mouseX, mouseY, partialTick);
    }

    private int px(double mouse) {
        return (int) (mouse * minecraft.getWindow().getGuiScale());
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        host.mouseMove(px(mouseX), px(mouseY));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        host.mousePress(px(mouseX), px(mouseY), button);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        host.mouseRelease(px(mouseX), px(mouseY), button);
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        host.mouseMove(px(mouseX), px(mouseY));
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        host.mouseWheel(px(mouseX), px(mouseY), delta);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        host.keyPress(key, scan, mods);
        return true;
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        if (key != GLFW.GLFW_KEY_ESCAPE) {
            host.keyRelease(key, scan, mods);
        }
        return true;
    }

    @Override
    public boolean charTyped(char c, int mods) {
        host.charTyped(c, mods);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        if (host.lookingUp()) {
            WebCovered.hold(this);
        } else {
            host.close();
        }
        super.removed();
    }
}
