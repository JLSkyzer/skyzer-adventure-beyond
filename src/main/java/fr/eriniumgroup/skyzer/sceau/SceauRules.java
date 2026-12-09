package fr.eriniumgroup.skyzer.sceau;

/** Réglages du Sceau en valeur (lus de la configuration serveur, ou {@link #defaults()} en test). */
public record SceauRules(long sessionMillis, int maxAccountsPerIp, int maxAttempts, long timeoutMillis, int iterations,
                         int minPasswordLength, long[] lockMillis, long lockResetMillis) {

    public static SceauRules defaults() {
        return new SceauRules(12 * 3_600_000L, 3, 5, 60_000L, 210_000, 6, new long[]{60_000L, 300_000L, 1_800_000L}, 24 * 3_600_000L);
    }
}
