package fr.eriniumgroup.skyzer.client.screens.title;

/**
 * Passage de la scène native à la page : natif tant qu'elle n'a pas peint, fondu à la première image, abandon si
 * elle ne peint pas. Pur.
 */
public final class TitleTransition {

    public enum Stage { NATIVE, CROSSFADE, PAGE, UNAVAILABLE }

    public static final long FADE_MILLIS = 300;
    public static final long GIVE_UP_MILLIS = 10_000;

    private final long openedAt;
    private long paintedAt = -1;

    public TitleTransition(long openedAtMillis) {
        this.openedAt = openedAtMillis;
    }

    public Stage stage(long nowMillis, boolean painted, boolean webReady) {
        if (painted) {
            if (paintedAt < 0) {
                paintedAt = nowMillis;
            }
            return nowMillis - paintedAt < FADE_MILLIS ? Stage.CROSSFADE : Stage.PAGE;
        }
        if (!webReady || nowMillis - openedAt >= GIVE_UP_MILLIS) {
            return Stage.UNAVAILABLE;
        }
        return Stage.NATIVE;
    }

    public float pageAlpha(long nowMillis) {
        if (paintedAt < 0) {
            return 0;
        }
        return Math.max(0, Math.min(1, (nowMillis - paintedAt) / (float) FADE_MILLIS));
    }
}
