package fr.eriniumgroup.skyzer.earlywindow.scene;

/** Dégradé signature de la barre : {@code #a855f7 → #38bdf8 → #fb923c} (mêmes arrêts dans {@code bar.frag}). */
public final class GradientBar {

    private static final int[] STOPS = {0xA855F7, 0x38BDF8, 0xFB923C};

    private GradientBar() {}

    public static int argbAt(double f) {
        double x = Math.max(0, Math.min(1, f)) * 2;
        int i = x < 1 ? 0 : 1;
        double u = x - i;
        int argb = 0xFF000000;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int a = (STOPS[i] >> shift) & 0xFF;
            int b = (STOPS[i + 1] >> shift) & 0xFF;
            argb |= (int) Math.round(a + (b - a) * u) << shift;
        }
        return argb;
    }
}
