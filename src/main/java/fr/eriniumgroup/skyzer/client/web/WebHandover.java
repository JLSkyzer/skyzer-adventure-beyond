package fr.eriniumgroup.skyzer.client.web;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.jetbrains.annotations.Nullable;

/**
 * D'une page à l'autre sans éclair : la dernière image de la page quittée reste affichée jusqu'à la première de la suivante.
 * Une seule vue attend à la fois, et jamais plus de {@value #TICKS} ticks.
 */
final class WebHandover {

    private static final int TICKS = WebPageHost.READY_TICKS;

    @Nullable private static WebView left;
    private static int ticks;

    private WebHandover() {}

    /** La page quittée : fermée plus tard si une autre la suit, aussitôt sinon ({@link #tick}). */
    static void hold(WebView view) {
        release();
        left = view;
        ticks = 0;
    }

    static boolean holding() {
        return left != null;
    }

    static boolean draw(GuiGraphics g, int x, int y, int w, int h) {
        if (left == null) {
            return false;
        }
        left.draw(g, x, y, w, h);
        return true;
    }

    static void release() {
        if (left != null) {
            left.close();
            left = null;
        }
    }

    static void tick() {
        if (left != null && (++ticks > TICKS || !(Minecraft.getInstance().screen instanceof WebStateScreen))) {
            release();
        }
    }
}
