package fr.eriniumgroup.skyzer.space;

import net.minecraftforge.common.ForgeConfigSpec;

/** Section {@code space} de {@code skyzer_beyond-server.toml}. L'interrupteur général est dans {@code WorldFlags}. */
public final class SpaceConfig {

    public static ForgeConfigSpec.IntValue OXYGEN_INTERVAL;
    public static ForgeConfigSpec.IntValue DISTRIBUTOR_RECHARGE;
    public static ForgeConfigSpec.IntValue FUSION_TRANSFER;
    public static ForgeConfigSpec.DoubleValue PARACHUTE_DEPLOY_FALL;
    public static ForgeConfigSpec.DoubleValue PARACHUTE_FALL_SPEED;
    public static ForgeConfigSpec.IntValue PROPULSOR_CAPACITY;
    public static ForgeConfigSpec.IntValue PROPULSOR_PER_TICK;
    public static ForgeConfigSpec.DoubleValue PROPULSOR_VERTICAL;
    public static ForgeConfigSpec.DoubleValue PROPULSOR_HORIZONTAL;
    public static ForgeConfigSpec.BooleanValue FUSION_MOBILITY;
    public static ForgeConfigSpec.BooleanValue FUSION_IN_PVP;
    public static ForgeConfigSpec.IntValue FUSION_LOCK_TICKS;
    public static ForgeConfigSpec.DoubleValue GLIDE_FALL;
    public static ForgeConfigSpec.DoubleValue GLIDE_MAX;
    public static ForgeConfigSpec.DoubleValue BOOST_VERTICAL;
    public static ForgeConfigSpec.DoubleValue BOOST_HORIZONTAL;
    public static ForgeConfigSpec.IntValue BOOST_COOLDOWN;
    public static ForgeConfigSpec.IntValue BOOSTS_PER_AIRTIME;
    public static ForgeConfigSpec.BooleanValue METEOR_ENABLED;
    public static ForgeConfigSpec.IntValue METEOR_MIN_INTERVAL;
    public static ForgeConfigSpec.IntValue METEOR_MAX_INTERVAL;
    public static ForgeConfigSpec.IntValue METEOR_DURATION;
    public static ForgeConfigSpec.IntValue METEOR_WARNING;
    public static ForgeConfigSpec.IntValue METEOR_RADIUS;
    public static ForgeConfigSpec.IntValue METEORS_PER_MINUTE;
    public static ForgeConfigSpec.IntValue METEOR_CRATER;
    public static ForgeConfigSpec.IntValue METEOR_FUSIONITE_MIN;
    public static ForgeConfigSpec.IntValue METEOR_FUSIONITE_MAX;

    private SpaceConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("space");
        b.push("equipment");
        OXYGEN_INTERVAL = b.comment("Ticks between two millibuckets of oxygen.").defineInRange("oxygen_interval_ticks", 12, 1, 200);
        DISTRIBUTOR_RECHARGE = b.defineInRange("distributor_recharge_mb_per_second", 5, 0, 1000);
        FUSION_TRANSFER = b.defineInRange("fusion_transfer_mb_per_second", 10, 0, 1000);
        b.pop();
        b.push("parachute");
        PARACHUTE_DEPLOY_FALL = b.defineInRange("deploy_fall", 4.0, 1.0, 64.0);
        PARACHUTE_FALL_SPEED = b.defineInRange("max_fall_speed", 0.3, 0.05, 2.0);
        b.pop();
        b.push("propulsor");
        PROPULSOR_CAPACITY = b.defineInRange("energy_capacity", 100_000, 1000, 10_000_000);
        PROPULSOR_PER_TICK = b.defineInRange("energy_per_tick", 40, 1, 10_000);
        PROPULSOR_VERTICAL = b.defineInRange("max_vertical_speed", 0.5, 0.1, 2.0);
        PROPULSOR_HORIZONTAL = b.defineInRange("max_horizontal_speed", 0.6, 0.1, 2.0);
        b.pop();
        b.push("fusion_suit");
        FUSION_MOBILITY = b.define("mobility_enabled", true);
        FUSION_IN_PVP = b.comment("If false, glide and boosts lock after PvP damage.").define("mobility_in_pvp", false);
        FUSION_LOCK_TICKS = b.defineInRange("combat_lock_ticks", 100, 0, 2400);
        GLIDE_FALL = b.defineInRange("glide_fall_speed", 0.12, 0.02, 1.0);
        GLIDE_MAX = b.defineInRange("glide_max_speed", 0.6, 0.1, 2.0);
        BOOST_VERTICAL = b.defineInRange("boost_vertical", 0.8, 0.0, 2.0);
        BOOST_HORIZONTAL = b.defineInRange("boost_horizontal", 0.5, 0.0, 2.0);
        BOOST_COOLDOWN = b.defineInRange("boost_cooldown_ticks", 40, 5, 1200);
        BOOSTS_PER_AIRTIME = b.defineInRange("boosts_per_airtime", 2, 1, 10);
        b.pop();
        b.push("meteor_shower");
        METEOR_ENABLED = b.define("enabled", true);
        METEOR_MIN_INTERVAL = b.defineInRange("min_interval_ticks", 72_000, 1200, 1_728_000);
        METEOR_MAX_INTERVAL = b.defineInRange("max_interval_ticks", 144_000, 1200, 1_728_000);
        METEOR_DURATION = b.defineInRange("duration_ticks", 6000, 200, 72_000);
        METEOR_WARNING = b.defineInRange("warning_ticks", 1200, 0, 12_000);
        METEOR_RADIUS = b.defineInRange("radius", 96, 16, 256);
        METEORS_PER_MINUTE = b.defineInRange("meteors_per_minute", 6, 1, 60);
        METEOR_CRATER = b.defineInRange("crater_radius", 2, 0, 4);
        METEOR_FUSIONITE_MIN = b.defineInRange("fusionite_min", 1, 1, 16);
        METEOR_FUSIONITE_MAX = b.defineInRange("fusionite_max", 3, 1, 16);
        b.pop();
        b.pop();
    }
}
