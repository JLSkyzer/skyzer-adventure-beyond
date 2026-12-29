package fr.eriniumgroup.skyzer.client.toast;

import fr.eriniumgroup.skyzer.screens.ScreensClientConfig;
import fr.eriniumgroup.skyzer.warehouse.WarehouseSounds;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Supplier;

/** Toast natif à la direction artistique du pack (partagé : Chroniques, Contrats, Codex, quotidien). */
public final class SkyzerToast implements Toast {

    public enum Kind {
        QUEST(0xFFFAC775), CONTRACT(0xFFFBBF24), CODEX(0xFFA855F7), DAILY(0xFF34D399), MESSENGER(0xFF22D3EE),
        WAREHOUSE(0xFF34D399, WarehouseSounds.READY), WAREHOUSE_BLOCKED(0xFFFF7A45, WarehouseSounds.BLOCKED);

        final int accent;
        private final Supplier<SoundEvent> sound;

        Kind(int accent) {
            this(accent, () -> SoundEvents.AMETHYST_BLOCK_CHIME);
        }

        Kind(int accent, Supplier<SoundEvent> sound) {
            this.accent = accent;
            this.sound = sound;
        }

        public SoundEvent sound() {
            return sound.get();
        }
    }

    private static final long DURATION_MS = 5_000;
    private static final int LINE = 11;
    private static final int BACKGROUND = 0xEB0D1117;
    private static final int BORDER = 0xFF21262D;
    private static final int DAWN = 0xFFFF7A45;
    private static final int SUBTITLE = 0xFF8B949E;

    private final Kind kind;
    private final Component title;
    private final Component subtitle;
    private final ItemStack icon;
    private boolean played;

    private SkyzerToast(Kind kind, Component title, Component subtitle, ItemStack icon) {
        this.kind = kind;
        this.title = title;
        this.subtitle = subtitle;
        this.icon = icon;
    }

    public static void show(Kind kind, Component title, Component subtitle, ItemStack icon) {
        AlertLog.add(title, subtitle, icon);
        if (ScreensClientConfig.get(ScreensClientConfig.TOASTS)) {
            Minecraft.getInstance().getToasts().addToast(new SkyzerToast(kind, title, subtitle, icon));
        }
    }

    @Override
    public Visibility render(GuiGraphics g, ToastComponent toasts, long time) {
        if (!played) {
            played = true;
            if (ScreensClientConfig.get(ScreensClientConfig.TOAST_SOUNDS)) {
                toasts.getMinecraft().getSoundManager().play(SimpleSoundInstance.forUI(kind.sound(), 1.0f, 1.0f));
            }
        }
        int w = width();
        int h = height();   // grandit avec le texte
        g.fill(0, 0, w, h, BACKGROUND);
        g.renderOutline(0, 0, w, h, BORDER);
        diamond(g, 3, 3);
        diamond(g, w - 4, 3);
        diamond(g, 3, h - 4);
        diamond(g, w - 4, h - 4);
        g.renderFakeItem(icon, 8, (h - 16) / 2);
        Font font = toasts.getMinecraft().font;
        int y = 7;
        for (FormattedCharSequence line : lines(font, title)) {
            g.drawString(font, line, 28, y, kind.accent, false);
            y += LINE;
        }
        for (FormattedCharSequence line : lines(font, subtitle)) {
            g.drawString(font, line, 28, y, SUBTITLE, false);
            y += LINE;
        }
        return time >= DURATION_MS * toasts.getNotificationDisplayTimeMultiplier() ? Visibility.HIDE : Visibility.SHOW;
    }

    /** Deux lignes au plus par texte : une traduction longue passe à la ligne au lieu d'être coupée. */
    private List<FormattedCharSequence> lines(Font font, Component text) {
        List<FormattedCharSequence> lines = font.split(text, width() - 34);
        return lines.size() > 2 ? lines.subList(0, 2) : lines;
    }

    @Override
    public int height() {
        Font font = Minecraft.getInstance().font;
        return Math.max(32, 10 + LINE * (lines(font, title).size() + lines(font, subtitle).size()));
    }

    private static void diamond(GuiGraphics g, int x, int y) {
        g.fill(x, y - 2, x + 1, y + 3, DAWN);
        g.fill(x - 1, y - 1, x + 2, y + 2, DAWN);
        g.fill(x - 2, y, x + 3, y + 1, DAWN);
    }
}
