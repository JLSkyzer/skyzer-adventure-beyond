package fr.eriniumgroup.skyzer.client.toast;

import fr.eriniumgroup.skyzer.client.web.WebPageHost;
import fr.eriniumgroup.skyzer.screens.ScreensClientConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Par-dessus une page qui occupe la fenêtre : les messages que l'on n'y verrait pas, et un signal quand on est blessé. La page
 * cache le chat, la barre d'action et les cœurs.
 */
public final class PageNotes {

    private static final int SHOWN = 3, WIDTH = 260;
    private static final long NOTE_MS = 6000, FADE_MS = 500, HURT_MS = 3000;
    private static final ResourceLocation ICONS = new ResourceLocation("textures/gui/icons.png");

    /** {@code bar} : message de la barre d'action, dont chacun remplace le précédent. */
    private record Note(Component text, boolean bar, long at) {}

    private static final List<Note> NOTES = new ArrayList<>();
    private static float health = -1;
    private static long hurtAt = -HURT_MS;

    private PageNotes() {}

    public static void forget() {
        NOTES.clear();
        health = -1;
    }

    public static void onMessage(ClientChatReceivedEvent e) {
        if (!WebPageHost.coversHud() || !ScreensClientConfig.get(ScreensClientConfig.PAGE_NOTES)) {
            return;
        }
        boolean bar = e instanceof ClientChatReceivedEvent.System s && s.isOverlay();
        String text = e.getMessage().getString();
        if (text.isBlank()) {
            return;
        }
        NOTES.removeIf(n -> bar && n.bar() || n.text().getString().equals(text));
        NOTES.add(new Note(e.getMessage(), bar, Util.getMillis()));
        while (NOTES.size() > SHOWN) {
            NOTES.remove(0);
        }
    }

    public static void onTick(TickEvent.ClientTickEvent e) {
        Player p = Minecraft.getInstance().player;
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        float now = p == null ? -1 : p.getHealth() + p.getAbsorptionAmount();
        if (now >= 0 && now < health - 0.01f) {
            hurtAt = Util.getMillis();
        }
        health = now;
        NOTES.removeIf(n -> Util.getMillis() - n.at() > NOTE_MS);
    }

    public static void onRender(ScreenEvent.Render.Post e) {
        if (!WebPageHost.coversHud()) {
            return;
        }
        GuiGraphics g = e.getGuiGraphics();
        g.pose().pushPose();
        g.pose().translate(0, 0, 320); // devant les objets des cases, derrière les infobulles
        long hurt = Util.getMillis() - hurtAt;
        if (hurt < HURT_MS && ScreensClientConfig.get(ScreensClientConfig.DAMAGE_SIGNAL)) {
            hurt(g, 1f - hurt / (float) HURT_MS);
        }
        notes(g);
        g.pose().popPose();
    }

    private static void notes(GuiGraphics g) {
        Font font = Minecraft.getInstance().font;
        int y = g.guiHeight() - 8;
        for (int i = NOTES.size() - 1; i >= 0; i--) {
            Note n = NOTES.get(i);
            long left = NOTE_MS - (Util.getMillis() - n.at());
            int alpha = (int) (255 * Mth.clamp(left / (float) FADE_MS, 0, 1));
            if (alpha < 8) {
                continue;
            }
            List<FormattedCharSequence> lines = font.split(n.text(), WIDTH);
            lines = lines.size() > 3 ? lines.subList(0, 3) : lines;
            int w = lines.stream().mapToInt(font::width).max().orElse(0) + 16, h = lines.size() * 10 + 8, x = (g.guiWidth() - w) / 2;
            y -= h;
            g.fill(x, y, x + w, y + h, alpha * 0xEE / 255 << 24 | 0x0D1117);
            g.fill(x, y, x + 2, y + h, alpha << 24 | 0xFF7A45);
            for (int l = 0; l < lines.size(); l++) {
                g.drawString(font, lines.get(l), x + 9, y + 5 + l * 10, alpha << 24 | 0xE8EEFC, false);
            }
            y -= 4;
        }
    }

    /** Bords rouges qui s'effacent, et ce qu'il reste de vie. */
    private static void hurt(GuiGraphics g, float strength) {
        int w = g.guiWidth(), h = g.guiHeight();
        for (int i = 0; i < 14; i++) {
            g.renderOutline(i, i, w - 2 * i, h - 2 * i, (int) (strength * 170 * (14 - i) / 14) << 24 | 0xE02020);
        }
        Player p = Minecraft.getInstance().player;
        if (p == null) {
            return;
        }
        int x = w / 2 - 41, y = 6, halves = Mth.ceil(20 * p.getHealth() / Math.max(1, p.getMaxHealth()));
        g.fill(x - 5, y - 4, x + 87, y + 13, 0xEE0D1117);
        for (int i = 0; i < 10; i++) {
            g.blit(ICONS, x + i * 8, y, 16, 0, 9, 9);
            if (halves > i * 2) {
                g.blit(ICONS, x + i * 8, y, halves == i * 2 + 1 ? 61 : 52, 0, 9, 9);
            }
        }
    }
}
