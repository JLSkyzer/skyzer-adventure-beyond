package fr.eriniumgroup.skyzer.client.screens.inventory;

import fr.eriniumgroup.skyzer.chronicles.book.BookTab;
import fr.eriniumgroup.skyzer.chronicles.book.BookTabs;
import fr.eriniumgroup.skyzer.client.screens.skin.InventorySkin;
import fr.eriniumgroup.skyzer.client.screens.skin.MenuSkin;
import fr.eriniumgroup.skyzer.client.toast.AlertsScreen;
import fr.eriniumgroup.skyzer.client.web.CrestImages;
import fr.eriniumgroup.skyzer.client.web.settings.SettingsScreen;
import fr.eriniumgroup.skyzer.crew.Crest;
import fr.eriniumgroup.skyzer.screens.inventory.InventoryStatusNet;
import fr.eriniumgroup.skyzer.space.Space;
import fr.eriniumgroup.skyzer.space.SpaceNetwork;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebSetup;
import fr.eriniumgroup.skyzer.web.packet.C2SWebAction;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Le tiroir de l'inventaire : un bouton par onglet du livre (Chroniques, Équipage, Contrats…), l'Équipement spatial, les Destinations,
 * les Kits, les Échanges, les alertes et les réglages, collé au
 * panneau. À gauche, ou à droite quand le livre de recettes ou les cases d'un autre mod occupent la gauche.
 */
public final class InventoryRail extends AbstractWidget {

    private static final int CELL = 22, STEP = 24, COLUMNS = 2, PAD = 5;
    private static final int WIDTH = PAD * 2 + COLUMNS * STEP - (STEP - CELL);
    private static final Crest NO_CREW = new Crest("shield", "comet", 0x263042, 0x8B949E);
    public static final String SPACE = "space";
    /** Chaque onglet montre l'objet ou le bloc du mod qui lui correspond dans le monde. */
    private static final Map<String, String> ITEMS = Map.ofEntries(Map.entry("chronicles", "chronicles_book"), Map.entry("domain", "domain_beacon"),
            Map.entry("contracts", "tableau_contrats"), Map.entry("codex", "codex_fragment"), Map.entry("orders", "terminal_commande"), Map.entry("etals", "stall"),
            Map.entry("mail", "relais_postal"), Map.entry("daily", "autel_recompenses"), Map.entry(SPACE, "oxygen_mask"),
            Map.entry("warps", "arche_voyage"), Map.entry("kits", "presentoir_kits"), Map.entry("trades", "bill_100"),
            Map.entry("alerts", "minecraft:bell"), Map.entry("settings", "warehouse_tuner"));

    private record Entry(String id, Component name, ItemStack icon, Runnable open) {}

    private static Runnable page(String screen) {
        return () -> WebSetup.PACKETS.sendToServer(new C2SWebAction(screen, WebActionRouter.KIT_OPEN, "{}"));
    }

    /** Dernière réponse du serveur : montrée tout de suite à la prochaine ouverture, puis remplacée. */
    @Nullable
    private static InventoryStatusNet.Status status;

    private final AbstractContainerScreen<?> owner;
    private final List<Entry> entries = new ArrayList<>();
    private boolean onLeft;

    private InventoryRail(AbstractContainerScreen<?> owner) {
        super(0, 0, WIDTH, 0, Component.empty());
        this.owner = owner;
        for (BookTab t : BookTabs.tabs()) {
            entries.add(new Entry(t.id(), Component.translatable("skyzer_beyond.book.tab." + t.id()), icon(t.id()), page(t.screen())));
        }
        if (Space.clientActive) {
            entries.add(new Entry(SPACE, Component.translatable("skyzer_beyond.space.equipment.title"), icon(SPACE), () -> SpaceNetwork.REGISTRAR.sendToServer(new SpaceNetwork.C2SOpenEquipment())));
        }
        entries.add(new Entry("warps", Component.translatable("skyzer_beyond.essentials.warps.title"), icon("warps"), page("warps")));
        entries.add(new Entry("kits", Component.translatable("skyzer_beyond.essentials.kits.title"), icon("kits"), page("kits")));
        entries.add(new Entry("trades", Component.translatable("skyzer_beyond.exchange.trades.title"), icon("trades"), page("trades")));
        entries.add(new Entry("alerts", Component.translatable("skyzer_beyond.web.alerts.title"), icon("alerts"),
                () -> Minecraft.getInstance().setScreen(new AlertsScreen())));
        entries.add(new Entry("settings", Component.translatable("skyzer_beyond.web.settings.name"), icon("settings"),
                () -> Minecraft.getInstance().setScreen(new SettingsScreen(null))));
        int rows = (entries.size() + COLUMNS - 1) / COLUMNS;
        height = PAD * 2 + rows * STEP - (STEP - CELL);
        follow();
    }

    private static ItemStack icon(String id) {
        String name = ITEMS.getOrDefault(id, "chronicles_book");
        ResourceLocation item = name.contains(":") ? new ResourceLocation(name) : fr.eriniumgroup.skyzer.SkyzerBeyond.id(name);
        return new ItemStack(ForgeRegistries.ITEMS.getValue(item));
    }

    // ---------------------------------------------------------------- branchement

    public static void onInit(ScreenEvent.Init.Post e) {
        if (InventorySkin.covers(e.getScreen()) && e.getScreen() instanceof AbstractContainerScreen<?> s) {
            e.addListener(new InventoryRail(s));
            InventoryStatusNet.requestFromClient();
        }
    }

    public static void receive(InventoryStatusNet.Status s) {
        status = s;
    }

    public static void forget() {
        status = null;
    }

    /** Les effets actifs se rangent à droite de l'inventaire : ils s'écartent quand le tiroir y est. */
    public static void onEffects(ScreenEvent.RenderInventoryMobEffects e) {
        InventoryRail rail = of(e.getScreen());
        if (rail != null && rail.visible && !rail.onLeft) {
            e.addHorizontalOffset(WIDTH);
        }
    }

    @Nullable
    private static InventoryRail of(net.minecraft.client.gui.screens.Screen screen) {
        return screen.children().stream().filter(InventoryRail.class::isInstance).map(InventoryRail.class::cast).findFirst().orElse(null);
    }

    /** Place prise à côté de l'inventaire, dont JEI s'écarte. */
    @Nullable
    public static Rect2i area(net.minecraft.client.gui.screens.Screen screen) {
        InventoryRail r = of(screen);
        return r == null || !r.visible ? null : new Rect2i(r.getX(), r.getY(), r.width, r.height);
    }

    // ---------------------------------------------------------------- place

    private void follow() {
        boolean book = owner instanceof RecipeUpdateListener l && l.getRecipeBookComponent().isVisible();
        onLeft = !book && !owner.getClass().getName().startsWith("top.theillusivec4.curios.");
        setX(onLeft ? owner.getGuiLeft() - WIDTH + 1 : owner.getGuiLeft() + owner.getXSize() - 1);
        setY(Math.max(0, Math.min(owner.getGuiTop() + 4, owner.height - height - 2))); // plus haut que l'inventaire
        visible = getX() >= 0 && getX() + WIDTH <= owner.width;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        follow(); // le livre de recettes déplace l'inventaire pendant qu'il est ouvert
        super.render(g, mouseX, mouseY, partialTick);
    }

    private int cellX(int i) {
        return getX() + PAD + i % COLUMNS * STEP;
    }

    private int cellY(int i) {
        return getY() + PAD + i / COLUMNS * STEP;
    }

    private int at(double x, double y) {
        for (int i = 0; visible && i < entries.size(); i++) {
            if (x >= cellX(i) && x < cellX(i) + CELL && y >= cellY(i) && y < cellY(i) + CELL) {
                return i;
            }
        }
        return -1;
    }

    // ---------------------------------------------------------------- dessin

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int x = getX(), y = getY();
        g.fillGradient(x, y, x + width, y + height, 0xFF182032, 0xFF0E131F);
        g.renderOutline(x, y, width, height, MenuSkin.BORDER);
        // le bord collé au panneau s'efface : le tiroir en sort
        int seam = onLeft ? x + width - 1 : x;
        g.fillGradient(seam, y + 1, seam + 1, y + height - 1, 0xFF182032, 0xFF0E131F);
        int hovered = at(mouseX, mouseY);
        for (int i = 0; i < entries.size(); i++) {
            cell(g, entries.get(i), cellX(i), cellY(i), i == hovered);
        }
        if (hovered >= 0) {
            owner.setTooltipForNextRenderPass(tooltip(entries.get(hovered)));
        }
        if (owner instanceof InventoryScreen && status != null) {
            var font = Minecraft.getInstance().font;
            int right = owner.getGuiLeft() + 169, top = owner.getGuiTop() + 54; // au-dessus du bouton de tri de Quark
            g.drawString(font, status.balance(), right - font.width(status.balance()), top, 0xFFFBBF24, false);
        }
    }

    private void cell(GuiGraphics g, Entry e, int x, int y, boolean lit) {
        MenuSkin.box(g, x, y, CELL, CELL, lit ? 0xFF212C44 : 0xFF090D16, lit ? MenuSkin.DAWN : 0xFF29354D, lit);
        if (e.id().equals("crew")) {
            Crest crest = status != null && status.crest() != null ? status.crest() : NO_CREW;
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            g.blit(CrestImages.texture(crest), x + 3, y + 3, CELL - 6, CELL - 6, 0, 0, 64, 64, 64, 64);
        } else {
            g.renderItem(e.icon(), x + 3, y + 3);
        }
        InventoryStatusNet.Line line = line(e);
        if (line != null && line.due()) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 250); // devant l'objet
            MenuSkin.diamond(g, x + CELL - 4, y + 3, 3, 0xFF0B0F1A);
            MenuSkin.diamond(g, x + CELL - 4, y + 3, 2, MenuSkin.DAWN);
            g.pose().popPose();
        }
    }

    @Nullable
    private static InventoryStatusNet.Line line(Entry e) {
        return status == null ? null : status.lines().get(e.id());
    }

    private static List<FormattedCharSequence> tooltip(Entry e) {
        List<FormattedCharSequence> out = new ArrayList<>();
        out.add(e.name().getVisualOrderText());
        InventoryStatusNet.Line line = line(e);
        if (line != null) {
            out.add(line.text().copy().withStyle(line.due() ? ChatFormatting.GOLD : ChatFormatting.GRAY).getVisualOrderText());
        }
        return out;
    }

    // ---------------------------------------------------------------- clic

    /** Hors d'un bouton, le tiroir n'avale rien. */
    @Override
    protected boolean clicked(double mouseX, double mouseY) {
        return active && at(mouseX, mouseY) >= 0;
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        int i = at(mouseX, mouseY);
        if (i >= 0) {
            press(entries.get(i));
        }
    }

    /** Presse un bouton par son nom ; faux si l'écran ne l'a pas. */
    public static boolean press(net.minecraft.client.gui.screens.Screen screen, String id) {
        InventoryRail r = of(screen);
        Entry e = r == null ? null : r.entries.stream().filter(k -> k.id().equals(id)).findFirst().orElse(null);
        if (e != null) {
            r.press(e);
        }
        return e != null;
    }

    private void press(Entry e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        // l'inventaire se ferme côté serveur : l'objet tenu par la souris revient dans le sac au lieu de tomber
        mc.player.connection.send(new ServerboundContainerClosePacket(mc.player.containerMenu.containerId));
        mc.player.containerMenu.setCarried(ItemStack.EMPTY);
        mc.player.containerMenu = mc.player.inventoryMenu;
        e.open().run();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {}
}
