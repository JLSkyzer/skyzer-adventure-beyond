package fr.eriniumgroup.skyzer.client.screens.pause;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.book.BookTab;
import fr.eriniumgroup.skyzer.chronicles.book.BookTabs;
import fr.eriniumgroup.skyzer.client.screens.wiki.WikiScreen;
import fr.eriniumgroup.skyzer.client.web.WebFailure;
import fr.eriniumgroup.skyzer.client.web.WebOrigin;
import fr.eriniumgroup.skyzer.client.web.WebPages;
import fr.eriniumgroup.skyzer.client.web.WebScreen;
import fr.eriniumgroup.skyzer.screens.pause.PauseStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Le menu Échap : les entrées de Minecraft à gauche, le livre à droite. Le menu d'origine est initialisé à part, avec les
 * ajouts des autres mods : ses vrais boutons sont pressés d'ici, et ceux que l'on ne connaît pas sont dessinés tels quels
 * dans la bande du bas. Rien de ce qu'un mod y ajoute ne se perd.
 */
public final class SkyzerPauseScreen extends WebScreen {

    /** Les boutons de Minecraft et de Forge, avec leur nom dans la page, dans l'ordre d'affichage. */
    private static final List<Map.Entry<String, String>> KNOWN = List.of(
            Map.entry("menu.returnToGame", "back"), Map.entry("menu.options", "options"), Map.entry("fml.menu.mods", "mods"),
            Map.entry("gui.advancements", "advancements"), Map.entry("gui.stats", "stats"), Map.entry("menu.shareToLan", "lan"),
            Map.entry("menu.playerReporting", "reporting"), Map.entry("skyzer_beyond.sceau.pause.button", "seal"),
            Map.entry("menu.sendFeedback", "feedback"), Map.entry("menu.reportBugs", "bugs"),
            Map.entry("menu.returnToMenu", "leave"), Map.entry("menu.disconnect", "leave"));
    private static final int ROW = 22;
    private static final int GAP = 4;

    private final PauseScreen vanilla;
    private final List<AbstractButton> known;
    private final List<AbstractButton> foreign;
    private int strip;
    private boolean asked;
    private boolean retired;

    private SkyzerPauseScreen(PauseScreen vanilla, JsonObject init, List<AbstractButton> known, List<AbstractButton> foreign) {
        super(PauseStatus.SCREEN, init, null);
        this.vanilla = vanilla;
        this.known = known;
        this.foreign = foreign;
    }

    static SkyzerPauseScreen create(PauseScreen vanilla) {
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        vanilla.init(mc, w, h); // déclenche ScreenEvent.Init : les autres mods y posent leurs boutons
        List<AbstractButton> known = new ArrayList<>(), foreign = new ArrayList<>();
        for (GuiEventListener child : vanilla.children()) {
            if (child instanceof AbstractButton b && b.visible) {
                (rank(b) < KNOWN.size() ? known : foreign).add(b);
            }
        }
        known.sort(Comparator.comparingInt(SkyzerPauseScreen::rank));
        if (known.stream().noneMatch(b -> KNOWN.get(rank(b)).getValue().equals("leave"))) {
            throw new IllegalStateException("no way to leave the game in the original pause menu");
        }
        JsonObject init = new JsonObject();
        init.addProperty("name", mc.getUser().getName());
        init.addProperty("face", WebPages.avatarUrl(mc.player == null ? mc.getUser().getGameProfile().getId() : mc.player.getUUID()));
        JsonArray entries = new JsonArray();
        for (int i = 0; i < known.size(); i++) {
            AbstractButton b = known.get(i);
            JsonObject o = new JsonObject();
            o.addProperty("index", i);
            o.addProperty("id", KNOWN.get(rank(b)).getValue());
            o.addProperty("label", b.getMessage().getString());
            o.addProperty("active", b.active);
            entries.add(o);
        }
        init.add("entries", entries);
        JsonArray tabs = new JsonArray();
        for (BookTab t : BookTabs.tabs()) {
            JsonObject o = new JsonObject();
            o.addProperty("id", t.id());
            o.addProperty("screen", t.screen());
            tabs.add(o);
        }
        init.add("tabs", tabs);
        return new SkyzerPauseScreen(vanilla, init, known, foreign);
    }

    private static int rank(AbstractButton b) {
        if (b.getMessage().getContents() instanceof TranslatableContents t) {
            for (int i = 0; i < KNOWN.size(); i++) {
                if (KNOWN.get(i).getKey().equals(t.getKey())) {
                    return i;
                }
            }
        }
        return KNOWN.size();
    }

    /** Retiré de l'affichage : sa vue est fermée pour de bon, il ne peut pas resservir. */
    boolean retired() {
        return retired;
    }

    @Override
    protected void init() {
        super.init();
        strip = placeForeign();
        JsonObject patch = new JsonObject();
        patch.addProperty("strip", (double) strip / height);
        host().patch(patch);
        if (!asked) {
            asked = true;
            host().sendToServer("kit:open", new JsonObject());
        }
    }

    /** Range les boutons des autres mods en bas, à droite de la colonne ; rend la hauteur prise. */
    private int placeForeign() {
        if (foreign.isEmpty()) {
            return 0;
        }
        double u = Math.min(width / 960.0, height / 540.0);
        int left = (int) Math.ceil((236 + 28) * u), right = width - (int) Math.ceil(28 * u);
        List<int[]> at = new ArrayList<>();
        int x = left, row = 0;
        for (AbstractButton b : foreign) {
            int w = Math.min(b.getWidth(), right - left);
            if (x > left && x + w > right) {
                x = left;
                row++;
            }
            at.add(new int[]{x, row});
            x += w + GAP;
        }
        int taken = (row + 1) * ROW + (int) Math.ceil(14 * u);
        for (int i = 0; i < foreign.size(); i++) {
            AbstractButton b = foreign.get(i);
            b.setWidth(Math.min(b.getWidth(), right - left));
            b.setX(at.get(i)[0]);
            b.setY(height - taken + at.get(i)[1] * ROW);
            addRenderableWidget(b);
        }
        return taken;
    }

    /**
     * Certains mods dessinent l'icône de leur bouton par-dessus, une fois le menu d'origine affiché : ils sont prévenus comme
     * s'il l'était, et ne peuvent dessiner que dans la bande où leurs boutons sont rangés.
     */
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean shown = host().visible();
        foreign.forEach(b -> b.visible = shown);
        super.render(g, mouseX, mouseY, partialTick);
        if (strip > 0 && shown) {
            g.enableScissor(0, height - strip, width, height);
            try {
                MinecraftForge.EVENT_BUS.post(new ScreenEvent.Render.Post(vanilla, g, mouseX, mouseY, partialTick));
            } finally {
                g.flush();
                g.disableScissor();
            }
        }
    }

    @Override
    public void onState(JsonObject state) {
        host().patch(state); // le serveur n'envoie que la partie vivante : les entrées du jeu restent
    }

    @Override
    protected void drawUnpaintedBackground(GuiGraphics g) {
        g.fillGradient(0, 0, width, height, 0xC0060911, 0xD0060911);
        g.fill(0, 0, (int) (236 * Math.min(width / 960.0, height / 540.0)), height, 0xFF0B0F1A);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (AbstractButton b : foreign) {
            if (b.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void onPageMessage(String action, JsonObject payload) {
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            if (mc.screen != this) {
                return;
            }
            try {
                act(mc, action, payload);
            } catch (RuntimeException e) {
                SkyzerBeyond.LOGGER.warn("[skyzer_beyond] pause menu action {} failed", action, e);
            }
        });
    }

    private void act(Minecraft mc, String action, JsonObject payload) {
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
        if (action.equals("pause.press")) {
            int i = payload.get("index").getAsInt();
            if (i >= 0 && i < known.size() && known.get(i).active) {
                known.get(i).onPress();
            }
        } else if (action.equals("pause.wiki")) {
            mc.setScreen(new WikiScreen());
        } else if (action.equals("pause.tab")) {
            JsonObject open = new JsonObject();
            open.addProperty("screen", payload.get("screen").getAsString());
            WebOrigin.fromMenu(payload.has("at") ? payload.getAsJsonObject("at") : null);
            host().sendToServer("kit:open", open);
        }
    }

    @Override
    public void onFailure(WebFailure failure) {
        PauseEvents.fail(failure.name());
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            if (mc.screen == this) {
                mc.setScreen(new PauseScreen(true));
            }
        });
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    @Override
    public void removed() {
        retired = true;
        super.removed();
    }
}
