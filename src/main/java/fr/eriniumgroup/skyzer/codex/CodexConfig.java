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
        ENABLED = b.comment("Codex des Skyzer. À false : plus de fragments dans les coffres, lecture refusée ; rien n'est effacé.")
                .define("enabled", true);
        CONSUME_ON_READ = b.comment("Vrai : lire un nouveau fragment consomme l'objet.").define("consume_on_read", false);
        COMPASS_COOLDOWN_TICKS = b.comment("Délai entre deux recherches de la Boussole de résonance (ticks)")
                .defineInRange("compass_cooldown_ticks", 100, 20, 72_000);
        b.push("daily");
        DAILY_ENABLED = b.comment("Récompense de connexion. À false : plus de réclamation ni de rappel ; rien n'est effacé "
                + "(à la réactivation, les jours coupés comptent comme manqués).").define("enabled", true);
        DAILY_RESET_TIME = b.comment("Heure du changement de jour (HH:mm)").define("reset_time", "06:00");
        DAILY_TIMEZONE = b.comment("Fuseau (ex. Europe/Paris) ; vide = celui du serveur").define("timezone", "");
        DAILY_REMINDER = b.comment("Rappel à la connexion quand la récompense attend").define("reminder_on_login", true);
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
