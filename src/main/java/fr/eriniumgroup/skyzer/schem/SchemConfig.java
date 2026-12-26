package fr.eriniumgroup.skyzer.schem;

import net.minecraftforge.common.ForgeConfigSpec;

/** Section {@code schem} du fichier serveur (cahier §14 quater). */
public final class SchemConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.ConfigValue<String> FALLBACK_BLOCK;
    public static ForgeConfigSpec.IntValue TICKS_BUDGET_MILLIS;
    public static ForgeConfigSpec.IntValue MAX_BLOCKS_PER_TICK;

    private SchemConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("schem");
        ENABLED = b.comment("If false: no .schem structure is placed.").define("enabled", true);
        FALLBACK_BLOCK = b.comment("Block placed instead of a block missing from the game (mod not installed).").define("fallbackBlock", "minecraft:stone");
        TICKS_BUDGET_MILLIS = b.comment("Placement budget per server tick, in milliseconds.").defineInRange("ticksBudgetMillis", 20, 1, 45);
        MAX_BLOCKS_PER_TICK = b.comment("Maximum blocks placed per server tick.").defineInRange("maxBlocksPerTick", 20_000, 100, 1_000_000);
        b.pop();
    }

    /** Bloc de repli courant ; la valeur par défaut si la configuration n'est pas encore chargée (tests, démarrage). */
    public static String fallbackId() {
        try {
            return FALLBACK_BLOCK.get();
        } catch (RuntimeException e) {
            return "minecraft:stone";
        }
    }
}
