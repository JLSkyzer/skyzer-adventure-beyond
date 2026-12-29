package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.web.HybridMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.lwjgl.glfw.GLFW;

import java.util.Map;

/**
 * Écran à vraies cases et page web (§14 bis) : la page occupe toute la fenêtre et laisse la place des cases, le jeu y dessine
 * les cases, les objets, l'objet porté et les infobulles. Le clic va au conteneur sur une case (ou si l'appui y a commencé, ou
 * pendant un glisser-déposer), sinon à la page. Maj+clic, glisser-déposer, JEI : ceux d'{@link AbstractContainerScreen}.
 *
 * <p>Le conteneur vit dans son propre repère, celui des cases ({@link PageSlots}) : la souris y est convertie avant chaque appel.
 */
public abstract class HybridWebScreen<M extends AbstractContainerMenu & HybridMenu> extends AbstractContainerScreen<M>
        implements WebStateScreen, WebPageHost.Owner {

    private final String screenId;
    private final WebPageHost host;
    private final PageSlots cells;
    private boolean opened;
    private boolean pressStartedOnSlot;
    private JsonObject slotsAt = new JsonObject();

    protected HybridWebScreen(M menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.screenId = menu.webScreen();
        this.host = new WebPageHost(screenId, new JsonObject(), null, this);
        this.cells = new PageSlots(menu);
    }

    @Override
    public String screenId() {
        return screenId;
    }

    @Override
    public final WebPageHost host() {
        return host;
    }

    @Override
    public boolean stillOpen() {
        var player = Minecraft.getInstance().player;
        return player != null && player.containerMenu == menu;
    }

    @Override
    protected void init() {
        // l'écran prend toute la fenêtre : la liste de JEI n'a plus de place à ses côtés
        imageWidth = width;
        imageHeight = height;
        super.init();
        WebCovered.back(this);
        int pw = minecraft.getWindow().getWidth(), ph = minecraft.getWindow().getHeight();
        double scale = WebPageHost.pageScale();
        cells.scale(scale);
        if (!opened) {
            opened = true;
            host.open(pw, ph, scale);
        } else {
            host.resize(pw, ph, scale);
        }
        cells.place(slotsAt, scale);
        host.layout(layoutJson(scale));
    }

    private JsonObject layoutJson(double scale) {
        JsonObject l = new JsonObject();
        l.addProperty("slot", cells.cell(scale));
        l.add("panel", JsonNull.INSTANCE);
        l.add("zones", new JsonArray());
        return l;
    }

    @Override
    public void onSlots(JsonObject at) {
        slotsAt = at;
        cells.place(at, WebPageHost.pageScale());
    }

    /** Coin de chaque zone montrée, en pixels de fenêtre (essais et films). */
    public Map<String, int[]> shownZones() {
        return cells.shown();
    }

    /** Milieu d'une case, en pixels de fenêtre (essais et films). */
    public int[] slotCenter(int index) {
        var s = menu.getSlot(index);
        return new int[]{(s.x + 8) * cells.scale(), (s.y + 8) * cells.scale()};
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

    /** Un objet porté se jette là où la page montre le jeu, nulle part ailleurs. */
    @Override
    public void onOutside(int button) {
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            if (mc.screen == this && !menu.getCarried().isEmpty() && button >= 0 && button < 2) {
                slotClicked(null, AbstractContainerMenu.SLOT_CLICKED_OUTSIDE, button, ClickType.PICKUP);
            }
        });
    }

    @Override
    public void onClose() {
        if (minecraft.player != null) {
            minecraft.player.closeContainer();
        }
        WebOrigin.leave(host);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        host.tick();
    }

    // ---------------------------------------------------------------- dessin

    private double guiScale() {
        return minecraft.getWindow().getGuiScale();
    }

    /** Du repère de l'interface à celui des cases. */
    private double at(double gui) {
        return gui * guiScale() / cells.scale();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        clearWidgets(); // boutons que d'autres mods posent sur tout écran à cases
        host.draw(g, 0, 0, width, height, this::drawUnpaintedBackground);
        if (!host.visible()) {
            return;
        }
        float px = (float) (1 / guiScale()), k = px * cells.scale();
        double mx = minecraft.mouseHandler.xpos() * minecraft.getWindow().getWidth() / minecraft.getWindow().getScreenWidth();
        double my = minecraft.mouseHandler.ypos() * minecraft.getWindow().getHeight() / minecraft.getWindow().getScreenHeight();
        g.pose().pushPose();
        g.pose().scale(px, px, 1);
        cells.draw(g, WebPageHost.pageScale(), mx, my);
        g.pose().popPose();
        g.pose().pushPose();
        g.pose().scale(k, k, 1);
        super.render(g, (int) Math.floor(mx / cells.scale()), (int) Math.floor(my / cells.scale()), partialTick);
        g.pose().popPose();
        renderTooltip(g, mouseX, mouseY);
        if (menu.getCarried().isEmpty() && hoveredSlot == null) {
            host.drawTooltip(g, mouseX, mouseY);
        }
    }

    /** Tant que la page n'est pas prête, on voit encore le jeu. */
    protected void drawUnpaintedBackground(GuiGraphics g) {}

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        // la page et les cases sont déjà dessinées
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        // les titres sont dans la page
    }

    // ---------------------------------------------------------------- souris et clavier

    private int px(double v) {
        return (int) (v * guiScale());
    }

    @Override
    public void mouseMoved(double mx, double my) {
        host.mouseMove(px(mx), px(my));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        pressStartedOnSlot = cells.over(at(mx), at(my));
        if (pressStartedOnSlot) {
            return super.mouseClicked(at(mx), at(my), button);
        }
        host.mousePress(px(mx), px(my), button);
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (pressStartedOnSlot || isQuickCrafting) {
            return super.mouseDragged(at(mx), at(my), button, at(dx), at(dy));
        }
        host.mouseMove(px(mx), px(my));
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        boolean container = pressStartedOnSlot || isQuickCrafting;
        pressStartedOnSlot = false;
        if (container) {
            return super.mouseReleased(at(mx), at(my), button);
        }
        host.mouseRelease(px(mx), px(my), button);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (cells.over(at(mx), at(my))) {
            return super.mouseScrolled(at(mx), at(my), delta);
        }
        host.mouseWheel(px(mx), px(my), delta);
        return true;
    }

    @Override
    protected boolean hasClickedOutside(double mx, double my, int left, int top, int button) {
        return false; // toute la fenêtre est à l'écran ; jeter un objet : onOutside
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        boolean leaving = key == GLFW.GLFW_KEY_ESCAPE || !host.pageFocused() && minecraft.options.keyInventory.matches(key, scan);
        if (leaving && host.escape()) {
            return true;
        }
        if (host.pageFocused() && key != GLFW.GLFW_KEY_ESCAPE) {
            host.keyPress(key, scan, mods);
            return true;
        }
        if (hoveredSlot == null && host.lookUp(key, scan)) {
            return true;
        }
        if (!super.keyPressed(key, scan, mods)) {
            host.keyPress(key, scan, mods);
        }
        return true;
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        host.keyRelease(key, scan, mods);
        return host.pageFocused() || super.keyReleased(key, scan, mods);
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
        if (stillOpen()) {
            WebCovered.hold(this);
        } else {
            host.close();
        }
        super.removed();
    }
}
