package fr.eriniumgroup.skyzer.sceau;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** Section {@code sceau} du fichier serveur. */
public final class SceauConfig {

    public enum Mode { AUTO, ALWAYS }

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.EnumValue<Mode> MODE;
    public static ForgeConfigSpec.IntValue SESSION_HOURS;
    public static ForgeConfigSpec.IntValue MAX_ACCOUNTS_PER_IP;
    public static ForgeConfigSpec.IntValue MAX_ATTEMPTS;
    public static ForgeConfigSpec.ConfigValue<List<? extends Integer>> LOCK_MINUTES;
    public static ForgeConfigSpec.IntValue LOCK_RESET_HOURS;
    public static ForgeConfigSpec.IntValue LOGIN_TIMEOUT_SECONDS;
    public static ForgeConfigSpec.IntValue ITERATIONS;
    public static ForgeConfigSpec.IntValue MIN_PASSWORD_LENGTH;

    private SceauConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("sceau");
        ENABLED = b.comment("Faux : le Sceau ne s'applique jamais.").define("enabled", true);
        MODE = b.comment("AUTO : serveur dédié hors ligne seulement. ALWAYS : aussi en ligne et pour les invités d'un monde LAN.")
                .defineEnum("mode", Mode.AUTO);
        SESSION_HOURS = b.comment("Reconnexion sans mot de passe (même IP) pendant ce nombre d'heures ; 0 = jamais.")
                .defineInRange("sessionHours", 12, 0, 720);
        MAX_ACCOUNTS_PER_IP = b.comment("Comptes qu'une adresse IP peut inscrire ; 0 = illimité.").defineInRange("maxAccountsPerIp", 3, 0, 1000);
        MAX_ATTEMPTS = b.comment("Échecs de mot de passe par IP avant verrou.").defineInRange("maxAttempts", 5, 1, 20);
        LOCK_MINUTES = b.comment("Durées de verrou successives d'une IP (minutes).")
                .defineList("lockMinutes", List.of(1, 5, 30), o -> o instanceof Integer i && i > 0);
        LOCK_RESET_HOURS = b.comment("Heures sans échec après lesquelles le niveau de verrou est oublié.").defineInRange("lockResetHours", 24, 1, 720);
        LOGIN_TIMEOUT_SECONDS = b.comment("Délai maximal pour s'authentifier.").defineInRange("loginTimeoutSeconds", 60, 15, 600);
        ITERATIONS = b.comment("Itérations PBKDF2 imposées aux nouveaux comptes (plancher 210 000).")
                .defineInRange("iterations", 210_000, 210_000, 10_000_000);
        MIN_PASSWORD_LENGTH = b.comment("Longueur minimale d'un mot de passe (contrôlée par le client).").defineInRange("minPasswordLength", 6, 4, 64);
        b.pop();
    }

    public static SceauRules rules() {
        long[] locks = LOCK_MINUTES.get().stream().mapToLong(m -> m * 60_000L).toArray();
        if (locks.length == 0) {
            locks = new long[]{60_000L};
        }
        return new SceauRules(SESSION_HOURS.get() * 3_600_000L, MAX_ACCOUNTS_PER_IP.get(), MAX_ATTEMPTS.get(),
                LOGIN_TIMEOUT_SECONDS.get() * 1000L, ITERATIONS.get(), MIN_PASSWORD_LENGTH.get(), locks, LOCK_RESET_HOURS.get() * 3_600_000L);
    }
}
