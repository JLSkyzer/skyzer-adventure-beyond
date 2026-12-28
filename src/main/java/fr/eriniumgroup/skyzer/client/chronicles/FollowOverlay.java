package fr.eriniumgroup.skyzer.client.chronicles;

import fr.eriniumgroup.skyzer.chronicles.network.FollowPacket;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.screens.ScreensClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraftforge.client.gui.overlay.ForgeGui;

import java.util.List;

/** À gauche de l'écran : la quête suivie et ce qu'il lui reste. */
public final class FollowOverlay {

    private static final int WIDTH = 132, LINES = 4, ORANGE = 0xFFFF7A45, GREEN = 0xFF1D9E75;
    private static FollowPacket now = FollowPacket.NONE;

    private FollowOverlay() {}

    public static void show(FollowPacket m) {
        now = m;
    }

    public static void clear() {
        now = FollowPacket.NONE;
    }

    static void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (now.title() == null || mc.options.hideGui || mc.options.renderDebug || mc.screen != null
                || !ScreensClientConfig.get(ScreensClientConfig.FOLLOWED_QUEST)) {
            return;
        }
        // ce qui reste d'abord : une quête à dix objectifs tient en quatre lignes
        List<FollowPacket.Line> lines = now.lines().stream().filter(l -> l.current() < l.required()).limit(LINES).toList();
        int h = 22 + (now.claimable() ? 11 : lines.size() * 14), x = 4, y = Math.max(4, height * 2 / 5 - h / 2);
        g.fill(x, y, x + WIDTH, y + h, 0xB00B0F1A);
        g.fill(x, y, x + 1, y + h, now.claimable() ? ORANGE : GREEN);
        g.renderItem(now.icon(), x + 4, y + 2);
        text(g, mc.font, now.title(), x + 23, y + 6, WIDTH - 27, 0xFFF1F3F8);
        int top = y + 21;
        if (now.claimable()) {
            text(g, mc.font, Texts.tr("chronicles.follow.claim"), x + 6, top, WIDTH - 10, ORANGE);
            return;
        }
        for (FollowPacket.Line l : lines) {
            String count = l.required() > 1 ? l.current() + "/" + l.required() : "";
            int right = mc.font.width(count);
            text(g, mc.font, l.text(), x + 6, top, WIDTH - 14 - right, 0xFFB9C0D0);
            g.drawString(mc.font, count, x + WIDTH - 4 - right, top, 0xFFB9C0D0, false);
            g.fill(x + 6, top + 10, x + WIDTH - 4, top + 11, 0xFF263044);
            g.fill(x + 6, top + 10, x + 6 + (int) ((WIDTH - 10) * l.current() / Math.max(1, l.required())), top + 11, GREEN);
            top += 14;
        }
    }

    private static void text(GuiGraphics g, Font font, Component c, int x, int y, int room, int color) {
        if (font.width(c) <= room) {
            g.drawString(font, c, x, y, color, false);
            return;
        }
        FormattedText cut = FormattedText.composite(font.substrByWidth(c, room - font.width("…")), FormattedText.of("…"));
        g.drawString(font, Language.getInstance().getVisualOrder(cut), x, y, color, false);
    }
}
