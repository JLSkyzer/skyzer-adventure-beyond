package fr.eriniumgroup.skyzer.contracts;

import fr.eriniumgroup.skyzer.contracts.draw.RerollPricing;
import fr.eriniumgroup.skyzer.contracts.draw.ResetClock;
import net.minecraftforge.common.ForgeConfigSpec;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Locale;

/** Section {@code contracts} de la configuration serveur (§15). */
public final class ContractsConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.ConfigValue<String> RESET_TIME;
    public static ForgeConfigSpec.ConfigValue<String> WEEKLY_RESET_DAY;
    public static ForgeConfigSpec.ConfigValue<String> TIMEZONE;
    public static ForgeConfigSpec.IntValue FREE_REROLLS_PER_DAY;
    public static ForgeConfigSpec.ConfigValue<String> REROLL_PRICES;
    public static ForgeConfigSpec.IntValue DAILY_PER_ORDER;
    public static ForgeConfigSpec.IntValue WEEKLY_PER_ORDER;
    public static ForgeConfigSpec.DoubleValue BOSS_WEEKLY_CHANCE;
    public static ForgeConfigSpec.IntValue EXPLORE_CHECK_INTERVAL_TICKS;
    public static ForgeConfigSpec.IntValue COSMETIC_INTERVAL_TICKS;

    private static final long[] DEFAULT_PRICES = {500, 1000, 2000, 4000};

    private ContractsConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("contracts");
        ENABLED = b.comment("Contrats et Ordres. À false : plus de tirage, de progression ni de reroll ; rien n'est effacé.")
                .define("enabled", true);
        RESET_TIME = b.comment("Heure du renouvellement (HH:mm)").define("reset_time", "06:00");
        WEEKLY_RESET_DAY = b.comment("Jour du renouvellement hebdomadaire (MONDAY à SUNDAY)")
                .define("weekly_reset_day", "MONDAY");
        TIMEZONE = b.comment("Fuseau (ex. Europe/Paris) ; vide = celui du serveur").define("timezone", "");
        FREE_REROLLS_PER_DAY = b.comment("Rerolls gratuits par jour")
                .defineInRange("free_rerolls_per_day", 1, 0, 10);
        REROLL_PRICES = b.comment("Prix des rerolls payants du jour, en centimes, séparés par des virgules ; le dernier se répète")
                .define("reroll_prices", "500,1000,2000,4000");
        DAILY_PER_ORDER = b.comment("Contrats quotidiens par Ordre").defineInRange("daily_per_order", 1, 0, 3);
        WEEKLY_PER_ORDER = b.comment("Contrats hebdomadaires par Ordre").defineInRange("weekly_per_order", 1, 0, 3);
        BOSS_WEEKLY_CHANCE = b.comment("Chance qu'une chasse hebdomadaire vise un boss")
                .defineInRange("boss_weekly_chance", 0.25, 0.0, 1.0);
        EXPLORE_CHECK_INTERVAL_TICKS = b.comment("Délai entre deux contrôles des contrats d'exploration (ticks)")
                .defineInRange("explore_check_interval_ticks", 20, 5, 200);
        COSMETIC_INTERVAL_TICKS = b.comment("Délai entre deux émissions des particules cosmétiques (ticks)")
                .defineInRange("cosmetic_interval_ticks", 10, 5, 100);
        b.pop();
    }

    /** Interrupteur unique du système, relu à chaque appel. */
    public static boolean enabled() {
        return get(ENABLED, true);
    }

    public static <T> T get(ForgeConfigSpec.ConfigValue<T> value, T def) {
        try {
            return value.get();
        } catch (IllegalStateException e) {
            return def; // configuration serveur pas encore chargée
        }
    }

    /** Horloge des périodes ; une valeur illisible retombe sur la valeur par défaut. */
    public static ResetClock clock() {
        ZoneId zone = ZoneId.systemDefault();
        LocalTime time = LocalTime.of(6, 0);
        DayOfWeek day = DayOfWeek.MONDAY;
        try {
            String z = get(TIMEZONE, "").strip();
            if (!z.isEmpty()) {
                zone = ZoneId.of(z);
            }
        } catch (RuntimeException ignored) {
            // fuseau inconnu : celui du serveur
        }
        try {
            time = LocalTime.parse(get(RESET_TIME, "06:00").strip());
        } catch (RuntimeException ignored) {
            // heure illisible : 06:00
        }
        try {
            day = DayOfWeek.valueOf(get(WEEKLY_RESET_DAY, "MONDAY").strip().toUpperCase(Locale.ROOT));
        } catch (RuntimeException ignored) {
            // jour illisible : lundi
        }
        return new ResetClock(zone, time, day);
    }

    public static RerollPricing pricing() {
        return new RerollPricing(get(FREE_REROLLS_PER_DAY, 1), parsePrices(get(REROLL_PRICES, "500,1000,2000,4000")));
    }

    /** Liste illisible : les prix par défaut (jamais de reroll gratuit par erreur de saisie). */
    static long[] parsePrices(String text) {
        try {
            String[] parts = text.split(",");
            if (parts.length == 0) {
                return DEFAULT_PRICES.clone(); // « , » : sans prix, chaque reroll serait gratuit
            }
            long[] out = new long[parts.length];
            for (int i = 0; i < parts.length; i++) {
                out[i] = Long.parseLong(parts[i].strip());
                if (out[i] < 0 || out[i] > 100_000_000_000L) {
                    return DEFAULT_PRICES.clone();
                }
            }
            return out;
        } catch (NumberFormatException e) {
            return DEFAULT_PRICES.clone();
        }
    }
}
