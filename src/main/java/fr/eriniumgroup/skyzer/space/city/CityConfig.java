package fr.eriniumgroup.skyzer.space.city;

import net.minecraftforge.common.ForgeConfigSpec;

/** Section {@code city} de {@code skyzer_beyond-server.toml}. L'interrupteur est dans {@code WorldFlags}. */
public final class CityConfig {

    public static ForgeConfigSpec.IntValue VOID_KILL_Y;
    public static ForgeConfigSpec.IntValue QUARTER_COOLDOWN_MINUTES;
    public static ForgeConfigSpec.IntValue LAMPS_LIT_MINUTES;
    public static ForgeConfigSpec.BooleanValue REQUIRE_QUARTERS;
    public static ForgeConfigSpec.IntValue ALTAR_REARM_TICKS;
    public static ForgeConfigSpec.IntValue BOSS_LOOT_HOURS;
    public static ForgeConfigSpec.IntValue ALTAR_EMPTY_RADIUS;
    public static ForgeConfigSpec.IntValue ALTAR_RESET_AFTER_EMPTY_TICKS;
    public static ForgeConfigSpec.IntValue WAVE_FIRST;
    public static ForgeConfigSpec.IntValue WAVE_STEP;
    public static ForgeConfigSpec.IntValue WAVE_COUNT;
    public static ForgeConfigSpec.IntValue RIDDLE_ATTEMPTS;
    public static ForgeConfigSpec.BooleanValue FROST_STORM_ENABLED;
    public static ForgeConfigSpec.IntValue FROST_STORM_MIN_INTERVAL;
    public static ForgeConfigSpec.IntValue FROST_STORM_MAX_INTERVAL;
    public static ForgeConfigSpec.IntValue FROST_STORM_DURATION;
    public static ForgeConfigSpec.IntValue FROST_STORM_WARNING;
    public static ForgeConfigSpec.IntValue FROST_STORM_FOG;
    public static ForgeConfigSpec.IntValue FROST_STORM_ECHOES;
    public static ForgeConfigSpec.DoubleValue FROST_STORM_DAMAGE;
    public static ForgeConfigSpec.IntValue FROST_STORM_EFFECT_INTERVAL;
    public static ForgeConfigSpec.BooleanValue RESONANCE_ENABLED;
    public static ForgeConfigSpec.IntValue RESONANCE_MIN_INTERVAL;
    public static ForgeConfigSpec.IntValue RESONANCE_MAX_INTERVAL;
    public static ForgeConfigSpec.IntValue RESONANCE_DURATION;

    private CityConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("city");
        VOID_KILL_Y = b.comment("Below this height, a player in the City dies and their corpse returns to an island.")
                .defineInRange("void_kill_y", 20, -64, 200);
        QUARTER_COOLDOWN_MINUTES = b.defineInRange("quarter_cooldown_minutes", 60, 0, 10_080);
        LAMPS_LIT_MINUTES = b.defineInRange("lamps_lit_minutes", 30, 1, 1440);
        REQUIRE_QUARTERS = b.comment("The altar requires the four quarters to be completed.").define("require_quarters", true);
        ALTAR_REARM_TICKS = b.defineInRange("altar_rearm_ticks", 2400, 200, 72_000);
        BOSS_LOOT_HOURS = b.comment("Real hours before a player receives the full loot of the final boss again (reduced loot meanwhile, 0: always full).")
                .defineInRange("boss_full_loot_hours", 24, 0, 720);
        ALTAR_EMPTY_RADIUS = b.defineInRange("altar_empty_radius", 40, 16, 128);
        ALTAR_RESET_AFTER_EMPTY_TICKS = b.defineInRange("altar_reset_after_empty_ticks", 1200, 200, 72_000);
        WAVE_FIRST = b.comment("Workshop waves: size of the first one, extra per wave, number of waves.")
                .defineInRange("wave_first_size", 3, 1, 12);
        WAVE_STEP = b.defineInRange("wave_size_step", 2, 0, 8);
        WAVE_COUNT = b.defineInRange("wave_count", 3, 1, 6);
        RIDDLE_ATTEMPTS = b.defineInRange("riddle_attempts", 3, 1, 10);
        b.push("frost_storm");
        FROST_STORM_ENABLED = b.define("enabled", true);
        FROST_STORM_MIN_INTERVAL = b.defineInRange("min_interval_ticks", 144_000, 1200, 1_728_000);
        FROST_STORM_MAX_INTERVAL = b.defineInRange("max_interval_ticks", 288_000, 1200, 1_728_000);
        FROST_STORM_DURATION = b.defineInRange("duration_ticks", 12_000, 200, 72_000);
        FROST_STORM_WARNING = b.defineInRange("warning_ticks", 1200, 20, 12_000);
        FROST_STORM_FOG = b.defineInRange("fog_distance", 24, 8, 128);
        FROST_STORM_ECHOES = b.defineInRange("echo_multiplier", 4, 1, 10);
        FROST_STORM_DAMAGE = b.defineInRange("cold_damage_level1", 1.0, 0.0, 10.0);
        FROST_STORM_EFFECT_INTERVAL = b.defineInRange("effect_interval_ticks", 40, 10, 400);
        b.pop();
        b.push("resonance");
        RESONANCE_ENABLED = b.define("enabled", true);
        RESONANCE_MIN_INTERVAL = b.defineInRange("min_interval_ticks", 216_000, 1200, 1_728_000);
        RESONANCE_MAX_INTERVAL = b.defineInRange("max_interval_ticks", 432_000, 1200, 1_728_000);
        RESONANCE_DURATION = b.defineInRange("duration_ticks", 6000, 200, 72_000);
        b.pop();
        b.pop();
    }
}
