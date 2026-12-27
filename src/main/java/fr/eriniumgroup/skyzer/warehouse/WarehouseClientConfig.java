package fr.eriniumgroup.skyzer.warehouse;

import net.minecraftforge.common.ForgeConfigSpec;

/** Section {@code warehouse} de {@code skyzer_beyond-client.toml}, réglée dans Options → Musique et sons (S8.5). */
public final class WarehouseClientConfig {

    public static ForgeConfigSpec.DoubleValue ROBOTS, ALERTS;
    public static ForgeConfigSpec.BooleanValue MESSAGES;

    private WarehouseClientConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("warehouse");
        ROBOTS = b.comment("Volume of the Warehouse robots and blocks (0 to 1). Also in Options, Music & Sounds.").defineInRange("robotVolume", 1.0, 0, 1);
        ALERTS = b.comment("Volume of the Warehouse alerts: order ready, robot stuck (0 to 1).").defineInRange("alertVolume", 1.0, 0, 1);
        MESSAGES = b.comment("False: no message when an order is ready, only the sound.").define("alertMessages", true);
        b.pop();
    }
}
