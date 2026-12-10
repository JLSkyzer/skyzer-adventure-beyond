package fr.eriniumgroup.skyzer.vigie;

import fr.eriniumgroup.skyzer.vigie.logic.VigieSettings;
import net.minecraftforge.common.ForgeConfigSpec;

/** Réglages de la Vigie (section {@code vigie} du fichier serveur). */
public final class VigieConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.IntValue DEFAULT_INTERVAL, MIN_INTERVAL, MAX_CONDITIONS;
    public static ForgeConfigSpec.DoubleValue IDLE_POWER;

    private VigieConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("vigie");
        ENABLED = b.comment("Active la Vigie (bloc AE2). A false : les Vigies posees restent, sans lecture ni signal.")
                .define("enabled", true);
        DEFAULT_INTERVAL = b.comment("Intervalle de lecture du stock d'une Vigie neuve, en ticks.")
                .defineInRange("defaultIntervalTicks", VigieSettings.DEFAULT_INTERVAL_TICKS, 1, VigieSettings.MAX_INTERVAL_TICKS);
        MIN_INTERVAL = b.comment("Plancher de l'intervalle de lecture, en ticks.")
                .defineInRange("minIntervalTicks", 5, 1, VigieSettings.MAX_INTERVAL_TICKS);
        MAX_CONDITIONS = b.comment("Nombre maximal de conditions par Vigie.")
                .defineInRange("maxConditions", 8, 1, VigieSettings.HARD_MAX_CONDITIONS);
        IDLE_POWER = b.comment("Consommation au repos sur le reseau AE2, en AE par tick (appliquee a la pose du noeud).")
                .defineInRange("idlePowerAE", 1.0, 0.0, 1000.0);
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

    public static double idlePowerAE() {
        try {
            return IDLE_POWER.get();
        } catch (RuntimeException e) {
            return 1.0;
        }
    }

    private static int get(ForgeConfigSpec.IntValue v, int def) {
        try {
            return v.get();
        } catch (RuntimeException e) {
            return def;
        }
    }
}
