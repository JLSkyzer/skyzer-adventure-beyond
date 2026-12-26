package fr.eriniumgroup.skyzer.crew.crest;

import javax.annotation.Nullable;
import java.awt.image.BufferedImage;

/** Peint un blason : la forme dans la première couleur, le motif dans la seconde, un liseré autour. Logique pure. */
public final class CrestArt {

    /** Largeurs en parts du côté : liseré coloré, puis filet sombre. */
    private static final double RIM = 0.030, LINE = 0.028;
    private static final int NIGHT = 0x0B0F1A;

    private CrestArt() {}

    /** Pixels ARGB, {@code size} de côté ({@code size} divise {@value CrestMask#SIZE}). */
    public static int[] paint(CrestMask shapeMask, @Nullable CrestMask patternMask, int primary, int secondary, int size) {
        CrestMask shape = shapeMask.at(size), pattern = patternMask == null ? null : patternMask.at(size);
        float[] depth = shape.depth();
        double rim = Math.max(1, RIM * size), line = Math.max(1, LINE * size);
        int[] out = new int[size * size];
        for (int i = 0; i < out.length; i++) {
            int a = shape.alpha[i] & 255;
            if (a == 0) {
                continue;
            }
            int light = shape.light[i] & 255;
            int color = lit(primary, light);
            if (pattern != null) {
                // le motif reçoit aussi le relief de la forme sur laquelle il est posé
                int own = Math.max(0, Math.min(255, (pattern.light[i] & 255) + light - CrestMask.BASE));
                color = mix(color, lit(secondary, own), (pattern.alpha[i] & 255) / 255.0);
            }
            color = mix(NIGHT, color, step(depth[i], rim + line));
            color = mix(lit(secondary, light), color, step(depth[i], rim));
            out[i] = a << 24 | color;
        }
        return out;
    }

    /** 0 avant le bord, 1 après, avec un pixel de fondu. */
    private static double step(double v, double edge) {
        return Math.max(0, Math.min(1, v - edge + 0.5));
    }

    static int lit(int rgb, int light) {
        int target = light <= CrestMask.BASE ? 0 : 0xFFFFFF;
        double t = light <= CrestMask.BASE ? 1 - light / (double) CrestMask.BASE : (light - CrestMask.BASE) / 127.0;
        return mix(rgb, target, t);
    }

    private static int mix(int from, int to, double t) {
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int a = from >> shift & 255, b = to >> shift & 255;
            out |= (int) Math.round(a + (b - a) * t) << shift;
        }
        return out;
    }

    /** Distance au bord de la forme, en pixels (deux passes de chanfrein). Hors de l'image compte comme dehors. */
    static float[] depth(byte[] alpha, int n) {
        float[] d = new float[n * n];
        for (int i = 0; i < d.length; i++) {
            int a = alpha[i] & 255;
            d[i] = a >= 250 ? n : a / 255f;
        }
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                int i = y * n + x;
                float v = Math.min(at(d, n, x - 1, y), at(d, n, x, y - 1)) + 1;
                v = Math.min(v, Math.min(at(d, n, x - 1, y - 1), at(d, n, x + 1, y - 1)) + 1.4142f);
                d[i] = Math.min(d[i], v);
            }
        }
        for (int y = n - 1; y >= 0; y--) {
            for (int x = n - 1; x >= 0; x--) {
                int i = y * n + x;
                float v = Math.min(at(d, n, x + 1, y), at(d, n, x, y + 1)) + 1;
                v = Math.min(v, Math.min(at(d, n, x + 1, y + 1), at(d, n, x - 1, y + 1)) + 1.4142f);
                d[i] = Math.min(d[i], v);
            }
        }
        return d;
    }

    private static float at(float[] d, int n, int x, int y) {
        return x < 0 || y < 0 || x >= n || y >= n ? 0 : d[y * n + x];
    }

    public static byte[] png(int[] argb, int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        img.setRGB(0, 0, size, size, argb, 0, size);
        return CrestMask.encode(img);
    }
}
