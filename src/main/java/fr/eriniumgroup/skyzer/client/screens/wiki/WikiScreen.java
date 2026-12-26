package fr.eriniumgroup.skyzer.client.screens.wiki;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.client.web.WebScreen;
import fr.eriniumgroup.skyzer.web.WebClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import org.lwjgl.glfw.GLFW;

/** Le wiki du mod, embarqué dans le jar : aucune connexion. S'ouvre depuis le menu Échap et y ramène. */
public final class WikiScreen extends WebScreen {

    public static final String SCREEN = "wiki";
    /** Taille de fenêtre pour laquelle le site est dessiné ; au-delà il grossit, en deçà il se replie comme sur téléphone. */
    private static final double DESIGN_W = 1360, DESIGN_H = 765;

    private boolean searching;

    public WikiScreen() {
        super(SCREEN, new JsonObject(), null);
        host().local(true);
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
        mc.setScreen(mc.level == null ? null : new PauseScreen(true));
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }
}
