package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.web.HybridMenu;
import fr.eriniumgroup.skyzer.web.HybridPlacement;
import fr.eriniumgroup.skyzer.web.WebClientConfig;
import fr.eriniumgroup.skyzer.web.WebSlotZone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/**
 * Écran à vraies cases et page web (§14 bis) : la page dessine le décor plein écran, le jeu dessine les cases, les
 * objets, l'objet porté et les infobulles. Le clic va au conteneur dans une zone de cases (ou si l'appui y a commencé,
 * ou pendant un glisser-déposer), sinon à la page. Maj+clic, glisser-déposer, JEI : ceux d'{@link AbstractContainerScreen}.
 */
public abstract class HybridWebScreen<M extends AbstractContainerMenu & HybridMenu> extends AbstractContainerScreen<M>
        implements WebStateScreen, WebPageHost.Owner, fr.eriniumgroup.skyzer.web.SideAreaScreen {

    private final String screenId;
    private final WebPageHost host;
    private boolean opened;
    private boolean pressStartedInZone;

    /**
     * Écran caché par celui d'un autre mod (recettes de JEI) alors que son menu reste ouvert : sa page vit et reçoit toujours
     * l'état, on y revient telle quelle.
     */
    @javax.annotation.Nullable private static HybridWebScreen<?> covered;

    @javax.annotation.Nullable
    static HybridWebScreen<?> covered() {
        return covered;
    }

    private boolean menuOpen() {
        var player = Minecraft.getInstance().player;
        return player != null && player.containerMenu == menu;
    }

    /** Le menu s'est fermé pendant que l'écran était caché : personne d'autre ne fermera sa page. */
    static void tickCovered() {
        if (covered != null && (Minecraft.getInstance().screen == null || !covered.menuOpen())) {
            covered.host.close();
            covered = null;
        }
    }

    protected HybridWebScreen(M menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.screenId = menu.webScreen();
        this.imageWidth = menu.panelWidth();
        this.imageHeight = menu.panelHeight();
        this.host = new WebPageHost(screenId, new JsonObject(), null, this);
    }

    @Override
    public String screenId() {
        return screenId;
    }

    private double pageScale() {
        return minecraft.getWindow().getGuiScale() * WebClientConfig.SCALE.get();
    }

    @Override
    protected void init() {
        super.init();
        if (covered == this) {
            covered = null;
        }
        leftPos = placement().frameX();
        topPos = placement().frameY();
        int pw = minecraft.getWindow().getWidth(), ph = minecraft.getWindow().getHeight();
        if (!opened) {
            opened = true;
            host.open(pw, ph, pageScale());
        } else {
            host.resize(pw, ph, pageScale());
        }
        host.layout(layoutJson());
    }

    /** Rectangle du panneau latéral (unités d'interface), ou {@code null}. Sert à la page et à JEI, qui s'en écarte. */
    @javax.annotation.Nullable
    public net.minecraft.client.renderer.Rect2i sideRect() {
        HybridPlacement.Side s = placement().side();
        return s == null ? null : new net.minecraft.client.renderer.Rect2i(s.x(), s.y(), s.w(), s.h());
    }

    @Override
    @javax.annotation.Nullable
    public int[] sideArea() {
        var r = sideRect();
        return r == null ? null : new int[]{r.getX(), r.getY(), r.getWidth(), r.getHeight()};
    }

    private HybridPlacement placement() {
        return HybridPlacement.of(width, height, imageWidth, imageHeight, menu.sideWidth(), menu.sideAligned());
    }

    /** Zones et panneau en pixels CSS : coordonnées d'interface divisées par l'échelle des pages (D6). */
    private JsonObject layoutJson() {
        double k = 1.0 / WebClientConfig.SCALE.get();
        JsonObject panel = new JsonObject();
        panel.addProperty("x", leftPos * k);
        panel.addProperty("y", topPos * k);
        panel.addProperty("w", imageWidth * k);
        panel.addProperty("h", imageHeight * k);
        JsonArray zones = new JsonArray();
        for (WebSlotZone z : menu.zones()) {
            JsonObject o = new JsonObject();
            o.addProperty("id", z.id());
            // l'origine d'une case est celle de son objet (16) : la cellule (18) commence 1 unité plus haut et plus à gauche
            o.addProperty("x", (leftPos + z.x() - 1) * k);
            o.addProperty("y", (topPos + z.y() - 1) * k);
            o.addProperty("w", z.width() * k);
            o.addProperty("h", z.height() * k);
            zones.add(o);
        }
        JsonObject gui = new JsonObject();
        gui.addProperty("w", width * k);
        gui.addProperty("h", height * k);
        JsonObject l = new JsonObject();
        l.addProperty("cell", 18 * k);
        l.add("gui", gui);
        l.add("panel", panel);
        l.add("zones", zones);
        HybridPlacement.Side side = placement().side();
        if (side != null) {
            JsonObject so = new JsonObject();
            so.addProperty("x", side.x() * k);
            so.addProperty("y", side.y() * k);
            so.addProperty("w", side.w() * k);
            so.addProperty("h", side.h() * k);
            so.addProperty("zoom", side.zoom());
            l.add("side", so);
        }
        return l;
    }

    @Override
    public void onState(JsonObject state) {
        host.state(state);
    }

    @Override
    public void onPatch(JsonObject patch) {
        host.patch(patch);
    }

    @Override
    public void onPageMessage(String action, JsonObject payload) {
        host.sendToServer(action, payload);
    }

    @Override
    public void onFailure(WebFailure failure) {
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            if (mc.screen == this) {
                if (mc.player != null) {
                    mc.player.closeContainer();
                }
                mc.setScreen(new WebUnavailableScreen(null, failure, null));
            }
        });
    }

    @Override
    public void onPageClose() {
        Minecraft.getInstance().tell(this::onClose);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        host.tick();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        host.draw(g, 0, 0, width, height, gg -> gg.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF0D1117));
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        // les titres sont dans la page
    }

    private boolean inZone(double mx, double my) {
        for (WebSlotZone z : menu.zones()) {
            double x = leftPos + z.x(), y = topPos + z.y();
            if (mx >= x && my >= y && mx < x + z.width() && my < y + z.height()) {
                return true;
            }
        }
        return false;
    }

    private int px(double v) {
        return (int) (v * minecraft.getWindow().getGuiScale());
    }

    @Override
    public void mouseMoved(double mx, double my) {
        host.mouseMove(px(mx), px(my));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        pressStartedInZone = inZone(mx, my);
        // Hors du cadre, la page reçoit le clic (cartes latérales) ; seul un objet porté est lâché par le jeu.
        if (pressStartedInZone || (hasClickedOutside(mx, my, leftPos, topPos, button) && !menu.getCarried().isEmpty())) {
            return super.mouseClicked(mx, my, button);
        }
        host.mousePress(px(mx), px(my), button);
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (pressStartedInZone || isQuickCrafting) {
            return super.mouseDragged(mx, my, button, dx, dy);
        }
        host.mouseMove(px(mx), px(my));
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        boolean container = pressStartedInZone || isQuickCrafting;
        pressStartedInZone = false;
        if (container) {
            return super.mouseReleased(mx, my, button);
        }
        host.mouseRelease(px(mx), px(my), button);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (inZone(mx, my)) {
            return super.mouseScrolled(mx, my, delta);
        }
        host.mouseWheel(px(mx), px(my), delta);
        return true;
    }

    @Override
    protected boolean hasClickedOutside(double mx, double my, int left, int top, int button) {
        return mx < left || my < top || mx >= left + imageWidth || my >= top + imageHeight;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (host.pageFocused() && key != org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            host.keyPress(key, scan, mods);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        if (host.pageFocused()) {
            host.keyRelease(key, scan, mods);
            return true;
        }
        return super.keyReleased(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (host.pageFocused()) {
            host.charTyped(c, mods);
            return true;
        }
        return super.charTyped(c, mods);
    }

    @Override
    public void removed() {
        if (menuOpen()) {
            covered = this;
        } else {
            host.close();
        }
        super.removed();
    }
}
