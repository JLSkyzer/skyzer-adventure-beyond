package fr.eriniumgroup.skyzer.world.miniboss;

import net.minecraftforge.common.ForgeConfigSpec;

/** Réglages serveur des mini-boss errants (section {@code [miniboss]}). */
public final class MiniBossConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.IntValue CHECK_INTERVAL_TICKS;
    public static ForgeConfigSpec.IntValue MAX_ACTIVE;
    public static ForgeConfigSpec.IntValue MIN_DISTANCE_FROM_SPAWN;
    public static ForgeConfigSpec.IntValue PLAYER_COOLDOWN_TICKS;
    public static ForgeConfigSpec.BooleanValue ANNOUNCE;
    public static ForgeConfigSpec.IntValue ANNOUNCE_RADIUS;
    public static ForgeConfigSpec.IntValue DESPAWN_AFTER_EMPTY_TICKS;
    public static ForgeConfigSpec.IntValue MAX_LIFETIME_TICKS;
    public static ForgeConfigSpec.DoubleValue RELIC_CHANCE;
    public static ForgeConfigSpec.DoubleValue BRAMBLE_CHANCE;
    public static ForgeConfigSpec.DoubleValue AUTOMATON_CHANCE;
    public static ForgeConfigSpec.DoubleValue HERALD_CHANCE;

    private MiniBossConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("miniboss");
        ENABLED = b.comment("Mini-boss spawning (in addition to fauna.enabled of skyzer_beyond-world.toml).")
                .define("enabled", true);
        CHECK_INTERVAL_TICKS = b.defineInRange("checkIntervalTicks", 600, 20, 72_000);
        MAX_ACTIVE = b.defineInRange("maxActive", 3, 0, 20);
        MIN_DISTANCE_FROM_SPAWN = b.defineInRange("minDistanceFromSpawn", 512, 0, 100_000);
        PLAYER_COOLDOWN_TICKS = b.comment("Delay after a spawn near a player.")
                .defineInRange("playerCooldownTicks", 24_000, 0, 1_728_000);
        ANNOUNCE = b.define("announce", true);
        ANNOUNCE_RADIUS = b.comment("0: the whole dimension.").defineInRange("announceRadius", 256, 0, 100_000);
        DESPAWN_AFTER_EMPTY_TICKS = b.comment("After this long without a player within 128 blocks, the mini-boss leaves.")
                .defineInRange("despawnAfterEmptyTicks", 6_000, 100, 1_728_000);
        MAX_LIFETIME_TICKS = b.defineInRange("maxLifetimeTicks", 48_000, 200, 1_728_000);
        RELIC_CHANCE = b.comment("Relic chance per participant.").defineInRange("relicChance", 0.10, 0.0, 1.0);
        BRAMBLE_CHANCE = b.comment("Chance per check and per player, at night in forests.")
                .defineInRange("rupture_bramble_chance", 0.02, 0.0, 1.0);
        AUTOMATON_CHANCE = b.comment("Chance per check and per player, in mountains or badlands.")
                .defineInRange("rogue_automaton_chance", 0.015, 0.0, 1.0);
        HERALD_CHANCE = b.comment("Chance that a restored Ruin attracts the Herald.")
                .defineInRange("rupture_herald_chanceAfterRuin", 0.35, 0.0, 1.0);
        b.pop();
    }
}
