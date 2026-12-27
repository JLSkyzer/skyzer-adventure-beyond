package fr.eriniumgroup.skyzer.vigie;

import fr.eriniumgroup.skyzer.vigie.logic.VigieSettings;
import net.minecraftforge.common.ForgeConfigSpec;

/** Réglages de la Vigie (section {@code vigie} du fichier serveur). */
public final class VigieConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.IntValue DEFAULT_INTERVAL, MIN_INTERVAL, MAX_CONDITIONS;

    private VigieConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("vigie");
        ENABLED = b.comment("Enables the Watchtower (reads the Warehouse stock). If false: placed Watchtowers stay, with no reading or signal.")
                .define("enabled", true);
        DEFAULT_INTERVAL = b.comment("Stock reading interval of a new Watchtower, in ticks.")
                .defineInRange("defaultIntervalTicks", VigieSettings.DEFAULT_INTERVAL_TICKS, 1, VigieSettings.MAX_INTERVAL_TICKS);
        MIN_INTERVAL = b.comment("Minimum reading interval, in ticks.")
                .defineInRange("minIntervalTicks", 5, 1, VigieSettings.MAX_INTERVAL_TICKS);
        MAX_CONDITIONS = b.comment("Maximum number of conditions per Watchtower.")
                .defineInRange("maxConditions", 8, 1, VigieSettings.HARD_MAX_CONDITIONS);
        b.pop();
    }

    public static boolean enabled() {
        try {
            return ENABLED.get();
        } catch (RuntimeException e) {
            return true;
        }
    }

    public static int minIntervalTicks() {
        return get(MIN_INTERVAL, 5);
    }

    /** Intervalle d'une Vigie neuve, jamais sous le plancher. */
    public static int defaultIntervalTicks() {
        return Math.max(minIntervalTicks(), get(DEFAULT_INTERVAL, VigieSettings.DEFAULT_INTERVAL_TICKS));
    }

    public static int maxConditions() {
        return get(MAX_CONDITIONS, 8);
    }

    private static int get(ForgeConfigSpec.IntValue v, int def) {
        try {
            return v.get();
        } catch (RuntimeException e) {
            return def;
        }
    }
}
