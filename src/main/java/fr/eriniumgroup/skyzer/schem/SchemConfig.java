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
        ENABLED = b.comment("Faux : aucune structure .schem n'est posée.").define("enabled", true);
        FALLBACK_BLOCK = b.comment("Bloc posé à la place d'un bloc absent du jeu (mod non installé).").define("fallbackBlock", "minecraft:stone");
        TICKS_BUDGET_MILLIS = b.comment("Budget de pose par tick serveur, en millisecondes.").defineInRange("ticksBudgetMillis", 20, 1, 45);
        MAX_BLOCKS_PER_TICK = b.comment("Blocs posés au plus par tick serveur.").defineInRange("maxBlocksPerTick", 20_000, 100, 1_000_000);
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
