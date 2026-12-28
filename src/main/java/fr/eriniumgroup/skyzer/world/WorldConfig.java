package fr.eriniumgroup.skyzer.world;

import net.minecraftforge.common.ForgeConfigSpec;

/** Réglages serveur du contenu de monde (sections {@code [sentinels]} et {@code [ruins]}). Valeurs proposées. */
public final class WorldConfig {

    public static ForgeConfigSpec.DoubleValue SENTINEL_HEALTH;
    public static ForgeConfigSpec.DoubleValue SENTINEL_DAMAGE;

    public static ForgeConfigSpec.IntValue RUIN_WAKE_DAYS;

    private WorldConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("sentinels");
        SENTINEL_HEALTH = b.comment("Health multiplier of Sentinels created from now on.")
                .defineInRange("healthMultiplier", 1.0, 0.1, 10.0);
        SENTINEL_DAMAGE = b.comment("Damage multiplier of Sentinels created from now on.")
                .defineInRange("damageMultiplier", 1.0, 0.0, 10.0);
        b.pop();
        b.push("ruins");
        RUIN_WAKE_DAYS = b.comment("Real days without a visit before the Sentinels of a Ruin come back (0: never).")
                .defineInRange("wakeDays", 7, 0, 365);
        b.pop();
    }
}
