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
    public static ForgeConfigSpec.IntValue MAX_PENDING_PER_IP;
    public static ForgeConfigSpec.ConfigValue<List<? extends Integer>> LOCK_MINUTES;
    public static ForgeConfigSpec.IntValue LOCK_RESET_HOURS;
    public static ForgeConfigSpec.IntValue LOGIN_TIMEOUT_SECONDS;
    public static ForgeConfigSpec.IntValue ITERATIONS;
    public static ForgeConfigSpec.IntValue MIN_PASSWORD_LENGTH;

    private SceauConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("sceau");
        ENABLED = b.comment("If false: the Sceau never applies.").define("enabled", true);
        MODE = b.comment("AUTO: offline-mode dedicated server only. ALWAYS: also in online mode and for guests of a LAN world.")
                .defineEnum("mode", Mode.AUTO);
        SESSION_HOURS = b.comment("Login without a password (same IP) for this many hours; 0 = never.")
                .defineInRange("sessionHours", 12, 0, 720);
        MAX_ACCOUNTS_PER_IP = b.comment("Accounts an IP address can register; 0 = unlimited.").defineInRange("maxAccountsPerIp", 3, 0, 1000);
        MAX_ATTEMPTS = b.comment("Password failures before a lockout, per IP and per account.").defineInRange("maxAttempts", 5, 1, 20);
        MAX_PENDING_PER_IP = b.comment("Logins an IP address can leave waiting for a password at the same time.").defineInRange("maxPendingPerIp", 6, 1, 1000);
        LOCK_MINUTES = b.comment("Successive lockout durations of an IP (minutes).")
                .defineList("lockMinutes", List.of(1, 5, 30), o -> o instanceof Integer i && i > 0);
        LOCK_RESET_HOURS = b.comment("Hours without a failure after which the lockout level is forgotten.").defineInRange("lockResetHours", 24, 1, 720);
        LOGIN_TIMEOUT_SECONDS = b.comment("Maximum time to authenticate.").defineInRange("loginTimeoutSeconds", 60, 15, 600);
        ITERATIONS = b.comment("PBKDF2 iterations required for new accounts (minimum 210,000).")
                .defineInRange("iterations", 210_000, 210_000, 10_000_000);
        MIN_PASSWORD_LENGTH = b.comment("Minimum password length (checked by the client).").defineInRange("minPasswordLength", 6, 4, 64);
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
