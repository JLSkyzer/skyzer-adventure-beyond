package fr.eriniumgroup.skyzer.world.guardian;

import net.minecraftforge.common.ForgeConfigSpec;

/** Réglages serveur des Gardiens (section {@code [guardian]}). Valeurs proposées, équilibrage : Killian. */
public final class GuardianConfig {

    /** Valeurs d'un Gardien (section {@code guardian.<ordre>}). */
    public record Stats(ForgeConfigSpec.DoubleValue maxHealth, ForgeConfigSpec.DoubleValue attackDamage,
                        ForgeConfigSpec.DoubleValue armor, ForgeConfigSpec.DoubleValue speed) {
    }

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.DoubleValue MIN_DAMAGE_SHARE;
    public static ForgeConfigSpec.DoubleValue HP_PER_PLAYER;
    public static ForgeConfigSpec.DoubleValue DAMAGE_PER_PLAYER;
    public static ForgeConfigSpec.IntValue MAX_SCALE_PLAYERS;
    public static ForgeConfigSpec.IntValue ARENA_RADIUS;
    public static ForgeConfigSpec.IntValue PROTECTED_RADIUS;
    public static ForgeConfigSpec.IntValue RESET_AFTER_EMPTY_TICKS;
    public static ForgeConfigSpec.IntValue REARM_DELAY_TICKS;
    public static ForgeConfigSpec.IntValue COMPASS_RADIUS_CHUNKS;
    public static ForgeConfigSpec.DoubleValue RELIC_CHANCE;
    public static Stats SEVE;
    public static Stats ENGRENAGE;
    public static Stats ETOILES;

    private GuardianConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("guardian");
        ENABLED = b.comment("Arenas awaken their Guardian (in addition to the guardians.enabled switch of skyzer_beyond-world.toml).")
                .define("enabled", true);
        MIN_DAMAGE_SHARE = b.comment("Minimum share of the effective health to deal to receive the loot.")
                .defineInRange("minDamageShare", 0.02, 0.0, 0.5);
        HP_PER_PLAYER = b.defineInRange("hpPerExtraPlayer", 0.6, 0.0, 2.0);
        DAMAGE_PER_PLAYER = b.defineInRange("damagePerExtraPlayer", 0.2, 0.0, 1.0);
        MAX_SCALE_PLAYERS = b.defineInRange("maxScalePlayers", 8, 1, 32);
        ARENA_RADIUS = b.comment("Radius of the arena around its core.").defineInRange("arenaRadius", 24, 8, 64);
        PROTECTED_RADIUS = b.comment("Blocks around the core that players can neither break nor build on (0: none). The rest of the Ruin can always be mined.")
                .defineInRange("protectedRadius", 16, 0, 32);
        RESET_AFTER_EMPTY_TICKS = b.comment("After this long without a player, the Guardian withdraws (full health at the next awakening).")
                .defineInRange("resetAfterEmptyTicks", 1_200, 20, 72_000);
        REARM_DELAY_TICKS = b.comment("Rearm delay after a victory, in game ticks.")
                .defineInRange("rearmDelayTicks", 36_000, 0, 1_728_000);
        COMPASS_RADIUS_CHUNKS = b.comment("Search radius of the Resonance Compass.")
                .defineInRange("compassSearchRadiusChunks", 100, 8, 256);
        RELIC_CHANCE = b.comment("Chance, per participant, to receive the Guardian's relic.")
                .defineInRange("relicChance", 0.25, 0.0, 1.0);
        SEVE = stats(b, "seve", 300, 8, 6, 0.25);
        ENGRENAGE = stats(b, "engrenage", 500, 12, 12, 0.22);
        ETOILES = stats(b, "etoiles", 800, 16, 16, 0.28);
        b.pop();
    }

    private static Stats stats(ForgeConfigSpec.Builder b, String name, double hp, double damage, double armor, double speed) {
        b.push(name);
        Stats s = new Stats(b.defineInRange("maxHealth", hp, 1.0, 1024.0), b.defineInRange("attackDamage", damage, 0.0, 100.0),
                b.defineInRange("armor", armor, 0.0, 30.0), b.defineInRange("speed", speed, 0.05, 1.0));
        b.pop();
        return s;
    }

    public static ScalingRule scaling() {
        return new ScalingRule(HP_PER_PLAYER.get(), DAMAGE_PER_PLAYER.get(), MAX_SCALE_PLAYERS.get());
    }
}
