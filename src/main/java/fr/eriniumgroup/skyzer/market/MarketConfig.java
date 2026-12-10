package fr.eriniumgroup.skyzer.market;

import net.minecraftforge.common.ForgeConfigSpec;

/** Réglages du marché vivant (section {@code market} du fichier serveur). */
public final class MarketConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.IntValue WINDOW_HOURS, RECOVERY_PERCENT, FLOOR_PERCENT, HOUR_TICKS, SNAPSHOT_TICKS;
    public static ForgeConfigSpec.LongValue REFERENCE_VOLUME;

    private MarketConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("market");
        ENABLED = b.comment("Active le marche vivant : les prix de RACHAT du Comptoir baissent avec le volume vendu.")
                .define("enabled", true);
        WINDOW_HOURS = b.comment("Largeur de la fenetre glissante des volumes, en heures de marche.")
                .defineInRange("windowHours", 12, 1, 168);
        REFERENCE_VOLUME = b.comment("Volume vendu dans la fenetre qui divise le prix de rachat par deux.")
                .defineInRange("referenceVolume", 1000L, 1L, 1_000_000_000L);
        RECOVERY_PERCENT = b.comment("Remontee maximale du prix par heure de marche, en pourcent du prix de base.")
                .defineInRange("recoveryPercentPerHour", 10, 1, 100);
        FLOOR_PERCENT = b.comment("Plancher du prix de rachat, en pourcent du prix de base.")
                .defineInRange("floorPercent", 30, 0, 100);
        HOUR_TICKS = b.comment("Duree d'une heure de marche, en ticks. Baisser seulement pour un essai.")
                .defineInRange("marketHourTicks", 72000, 20, 72000);
        SNAPSHOT_TICKS = b.comment("Intervalle de la passe qui avance les etats et releve l'historique, en ticks.")
                .defineInRange("snapshotIntervalTicks", 1200, 20, 72000);
        b.pop();
    }

    private static int get(ForgeConfigSpec.IntValue v, int def) {
        try {
            return v.get();
        } catch (RuntimeException e) {
            return def;
        }
    }

    public static boolean enabled() {
        try {
            return ENABLED.get();
        } catch (RuntimeException e) {
            return true;
        }
    }

    public static long referenceVolume() {
        try {
            return REFERENCE_VOLUME.get();
        } catch (RuntimeException e) {
            return 1000L;
        }
    }

    public static int windowHours() {
        return get(WINDOW_HOURS, 12);
    }

    public static int recoveryPercentPerHour() {
        return get(RECOVERY_PERCENT, 10);
    }

    public static int floorPercent() {
        return get(FLOOR_PERCENT, 30);
    }

    public static int marketHourTicks() {
        return get(HOUR_TICKS, 72000);
    }

    public static int snapshotIntervalTicks() {
        return get(SNAPSHOT_TICKS, 1200);
    }
}
