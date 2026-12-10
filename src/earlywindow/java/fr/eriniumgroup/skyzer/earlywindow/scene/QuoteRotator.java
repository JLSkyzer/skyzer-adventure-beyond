package fr.eriniumgroup.skyzer.earlywindow.scene;

/** Rotation des citations du lore sous la barre. */
public final class QuoteRotator {

    private static final double FADE_MILLIS = 600;

    private QuoteRotator() {}

    public static int index(long tMillis, long intervalMillis, int count) {
        return count <= 0 || intervalMillis <= 0 ? 0 : (int) ((tMillis / intervalMillis) % count);
    }

    /** Fondu de 600 ms à l'entrée et à la sortie de chaque citation. */
    public static double alpha(long tMillis, long intervalMillis) {
        if (intervalMillis <= 0) {
            return 1;
        }
        long pos = tMillis % intervalMillis;
        return Math.max(0, Math.min(1, Math.min(pos, intervalMillis - pos) / FADE_MILLIS));
    }
}
