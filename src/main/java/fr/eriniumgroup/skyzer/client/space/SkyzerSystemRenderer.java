package fr.eriniumgroup.skyzer.client.space;

import earth.terrarium.adastra.client.utils.DimensionRenderingUtils;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Dessin du système Skyzer dans l'écran des planètes d'Ad Astra : soleil, Cité annelée et sa lune. */
public final class SkyzerSystemRenderer {

    private SkyzerSystemRenderer() {}

    public static void render(GuiGraphics g, ResourceLocation system, int width, int height) {
        if (!SkyzerDimensions.SKYZER_SYSTEM.equals(system)) {
            return;
        }
        // Ad Astra passe la taille de l'écran, pas le centre
        int x = width / 2;
        int y = height / 2;
        disc(g, x, y, 14, 0x55FFB45A);
        disc(g, x, y, 10, 0xFFFFE9C4);
        orbit(g, x, y, 60, 0xFF7F77DD);
        double t = DimensionRenderingUtils.getTicks() / 400.0;
        int cx = x + (int) Math.round(Math.cos(t) * 60);
        int cy = y + (int) Math.round(Math.sin(t) * 60);
        disc(g, cx, cy, 8, 0xFF6C5BB8);
        for (int dx = -14; dx <= 14; dx++) { // anneau incliné
            int ry = cy + Math.round(dx * 0.25f);
            if (Math.abs(dx) > 6) {
                g.fill(cx + dx, ry, cx + dx + 1, ry + 1, 0xFFB9AEF5);
            }
        }
        orbit(g, cx, cy, 14, 0x808B949E);
        double m = DimensionRenderingUtils.getTicks() / 90.0;
        disc(g, cx + (int) Math.round(Math.cos(m) * 14), cy + (int) Math.round(Math.sin(m) * 14), 3, 0xFF9AA6BA);
    }

    private static void disc(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.sqrt(r * r - dy * dy);
            g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }

    private static void orbit(GuiGraphics g, int cx, int cy, int r, int color) {
        int steps = r * 6;
        for (int i = 0; i < steps; i++) {
            double a = i * Math.PI * 2 / steps;
            int px = cx + (int) Math.round(Math.cos(a) * r);
            int py = cy + (int) Math.round(Math.sin(a) * r);
            g.fill(px, py, px + 1, py + 1, color);
        }
    }
}
