package fr.eriniumgroup.skyzer.codex;

import net.minecraftforge.common.ForgeConfigSpec;

/** Section {@code codex} (et sous-section {@code daily}) de la configuration serveur (§12, §15). */
public final class CodexConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.BooleanValue CONSUME_ON_READ;
    public static ForgeConfigSpec.IntValue COMPASS_COOLDOWN_TICKS;
    public static ForgeConfigSpec.BooleanValue DAILY_ENABLED;
    public static ForgeConfigSpec.ConfigValue<String> DAILY_RESET_TIME;
    public static ForgeConfigSpec.ConfigValue<String> DAILY_TIMEZONE;
    public static ForgeConfigSpec.BooleanValue DAILY_REMINDER;

    private CodexConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("codex");
        ENABLED = b.comment("Skyzer Codex. If false: no more fragments in chests, reading refused; nothing is erased.")
                .define("enabled", true);
        CONSUME_ON_READ = b.comment("True: reading a new fragment consumes the item; an already read one stays.").define("consume_on_read", true);
        COMPASS_COOLDOWN_TICKS = b.comment("Delay between two searches of the Resonance Compass (ticks)")
                .defineInRange("compass_cooldown_ticks", 100, 20, 72_000);
        b.push("daily");
        DAILY_ENABLED = b.comment("Daily login reward. If false: no more claims or reminders; nothing is erased "
                + "(once enabled again, the days it was off count as missed).").define("enabled", true);
        DAILY_RESET_TIME = b.comment("Time of the day change (HH:mm)").define("reset_time", "06:00");
        DAILY_TIMEZONE = b.comment("Time zone (e.g. Europe/Paris); empty = the server's").define("timezone", "");
        DAILY_REMINDER = b.comment("Reminder on login when the reward is waiting").define("reminder_on_login", true);
        b.pop();
        b.pop();
    }

    /** Valeur par défaut tant que la configuration serveur n'est pas chargée. */
    public static <T> T get(ForgeConfigSpec.ConfigValue<T> value, T def) {
        try {
            return value.get();
        } catch (IllegalStateException e) {
            return def;
        }
    }

    public static boolean enabled() {
        return get(ENABLED, true);
    }

    public static boolean dailyEnabled() {
        return get(DAILY_ENABLED, true);
    }
}
