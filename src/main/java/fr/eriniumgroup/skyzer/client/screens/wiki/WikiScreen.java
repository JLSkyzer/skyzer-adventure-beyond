package fr.eriniumgroup.skyzer.client.screens.wiki;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.client.web.WebScreen;
import fr.eriniumgroup.skyzer.web.packet.C2SWebAction;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebClientConfig;
import fr.eriniumgroup.skyzer.web.WebSetup;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import org.lwjgl.glfw.GLFW;

/** Le wiki du mod, embarqué dans le jar : aucune connexion. S'ouvre depuis le menu Échap ou une page du mod, et y ramène. */
public final class WikiScreen extends WebScreen {

    public static final String SCREEN = "wiki";
    /** Taille de fenêtre pour laquelle le site est dessiné ; au-delà il grossit, en deçà il se replie comme sur téléphone. */
    private static final double DESIGN_W = 1360, DESIGN_H = 765;

    private boolean searching;

    /** Page du mod où revenir ; vide : le menu Échap. */
    private final String from;

    public WikiScreen() {
        this("", "");
    }

    /** @param page fiche à montrer d'abord */
    public WikiScreen(String page, String from) {
        super(SCREEN, first(page), null);
        this.from = from;
        host().local(true);
    }

    private static JsonObject first(String page) {
        JsonObject o = new JsonObject();
        if (page.matches("[a-z0-9_-]{1,64}")) {
            o.addProperty("page", page);
        }
        return o;
    }

    /** Une page de lecture suit la taille de la fenêtre, pas l'échelle d'interface. */
    @Override
    protected double pageScale() {
        double fit = Math.min(minecraft.getWindow().getWidth() / DESIGN_W, minecraft.getWindow().getHeight() / DESIGN_H);
        return Math.max(1.0, fit) * WebClientConfig.SCALE.get();
    }

    @Override
    protected void drawUnpaintedBackground(GuiGraphics g) {
        g.fill(0, 0, width, height, 0xFF0B0F1A);
    }

    @Override
    public void onPageMessage(String action, JsonObject payload) {
        if (action.equals("wiki.searching")) {
            boolean on = payload.has("on") && payload.get("on").getAsBoolean();
            Minecraft.getInstance().tell(() -> searching = on);
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE && searching) {
            host().patch(closeSearch());
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    private static JsonObject closeSearch() {
        JsonObject o = new JsonObject();
        o.addProperty("closeSearch", System.nanoTime());
        return o;
    }

    @Override
    public void onClose() {
        Minecraft mc = Minecraft.getInstance();
        if (!from.isEmpty() && mc.getConnection() != null) {
            mc.setScreen(null);
            WebSetup.PACKETS.sendToServer(new C2SWebAction(from, WebActionRouter.KIT_OPEN, "{}"));
            return;
        }
        mc.setScreen(mc.level == null ? null : new PauseScreen(true));
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }
}
