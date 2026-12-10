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
        ENABLED = b.comment("Apparition naturelle du Planeur et du Glaneur (en plus de fauna.enabled de skyzer_beyond-world.toml).")
                .define("enabled", true);
        TAME_CHANCE = b.defineInRange("glider_tameChance", 0.25, 0.0, 1.0);
        GLIDE_SPEED = b.comment("Blocs par tick.").defineInRange("glider_glideSpeed", 0.5, 0.1, 1.5);
        SINK_RATE = b.comment("Descente en plané, blocs par tick (minimum 0,04 : en dessous le serveur expulse le pilote).")
                .defineInRange("glider_sinkRate", 0.06, GliderPhysics.MIN_SINK, 0.5);
        MAX_FLAPS = b.defineInRange("glider_maxFlaps", 5, 1, 20);
        FLAP_RECOVERY_TICKS = b.comment("Ticks au sol pour retrouver un battement.")
                .defineInRange("glider_flapRecoveryTicks", 60, 1, 1_200);
        PICKUP_RADIUS = b.comment("Rayon de ramassage du Glaneur autour de son maître.")
                .defineInRange("gleaner_pickupRadius", 6, 1, 16);
        MAX_OWNER_DISTANCE = b.defineInRange("gleaner_maxOwnerDistance", 24, 4, 64);
        b.pop();
    }
}
