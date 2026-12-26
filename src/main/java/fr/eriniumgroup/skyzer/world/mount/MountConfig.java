package fr.eriniumgroup.skyzer.world.mount;

import net.minecraftforge.common.ForgeConfigSpec;

/** Réglages serveur de la monture et du compagnon (section {@code [companions]}). */
public final class MountConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.DoubleValue TAME_CHANCE;
    public static ForgeConfigSpec.DoubleValue GLIDE_SPEED;
    public static ForgeConfigSpec.DoubleValue SINK_RATE;
    public static ForgeConfigSpec.IntValue MAX_FLAPS;
    public static ForgeConfigSpec.IntValue FLAP_RECOVERY_TICKS;
    public static ForgeConfigSpec.IntValue PICKUP_RADIUS;
    public static ForgeConfigSpec.IntValue MAX_OWNER_DISTANCE;

    private MountConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("companions");
        ENABLED = b.comment("Natural spawning of the Glider and the Gleaner (in addition to fauna.enabled of skyzer_beyond-world.toml).")
                .define("enabled", true);
        TAME_CHANCE = b.defineInRange("glider_tameChance", 0.25, 0.0, 1.0);
        GLIDE_SPEED = b.comment("Blocks per tick.").defineInRange("glider_glideSpeed", 0.5, 0.1, 1.5);
        SINK_RATE = b.comment("Gliding descent, blocks per tick (minimum 0.04: below that the server kicks the rider).")
                .defineInRange("glider_sinkRate", 0.06, GliderPhysics.MIN_SINK, 0.5);
        MAX_FLAPS = b.defineInRange("glider_maxFlaps", 5, 1, 20);
        FLAP_RECOVERY_TICKS = b.comment("Ticks on the ground to recover one wing flap.")
                .defineInRange("glider_flapRecoveryTicks", 60, 1, 1_200);
        PICKUP_RADIUS = b.comment("Pickup radius of the Gleaner around its owner.")
                .defineInRange("gleaner_pickupRadius", 6, 1, 16);
        MAX_OWNER_DISTANCE = b.defineInRange("gleaner_maxOwnerDistance", 24, 4, 64);
        b.pop();
    }
}
