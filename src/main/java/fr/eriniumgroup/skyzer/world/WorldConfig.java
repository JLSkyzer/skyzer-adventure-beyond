package fr.eriniumgroup.skyzer.world;

import net.minecraftforge.common.ForgeConfigSpec;

/** Réglages serveur du contenu de monde (section {@code [sentinels]}). Valeurs proposées. */
public final class WorldConfig {

    public static ForgeConfigSpec.DoubleValue SENTINEL_HEALTH;
    public static ForgeConfigSpec.DoubleValue SENTINEL_DAMAGE;

    private WorldConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("sentinels");
        SENTINEL_HEALTH = b.comment("Multiplicateur de la vie des Sentinelles créées ensuite.")
                .defineInRange("healthMultiplier", 1.0, 0.1, 10.0);
        SENTINEL_DAMAGE = b.comment("Multiplicateur des dégâts des Sentinelles créées ensuite.")
                .defineInRange("damageMultiplier", 1.0, 0.0, 10.0);
        b.pop();
    }
}
