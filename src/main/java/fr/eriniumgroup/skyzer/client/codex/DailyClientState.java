package fr.eriniumgroup.skyzer.client.codex;

/** Ce que le client sait de sa récompense de connexion ; sert à l'animation « prêt » de l'Autel. */
public final class DailyClientState {

    private static volatile boolean claimable;
    private static volatile long nextReset;

    private DailyClientState() {}

    /** @param millisToReset 0 : jamais (système désactivé) */
    public static void update(boolean now, long millisToReset) {
        claimable = now;
        nextReset = millisToReset > 0 ? System.currentTimeMillis() + millisToReset : 0;
    }

    /** Passée l'heure du changement de jour, la récompense attend de nouveau, sans paquet du serveur. */
    public static boolean claimable() {
        return claimable || (nextReset > 0 && System.currentTimeMillis() >= nextReset);
    }

    public static void clear() {
        claimable = false;
        nextReset = 0;
    }
}
