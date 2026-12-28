package fr.eriniumgroup.skyzer.chronicles;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** Section {@code chronicles} de la configuration serveur (§15). */
public final class ChroniclesConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.IntValue VISIT_CHECK_INTERVAL_TICKS;
    public static ForgeConfigSpec.IntValue POSSESSION_CHECK_INTERVAL_TICKS;
    public static ForgeConfigSpec.BooleanValue GIVE_STARTER_BOOK;
    public static ForgeConfigSpec.IntValue BOOK_PAGE_SIZE;
    public static ForgeConfigSpec.ConfigValue<List<? extends String>> ACT_DIMENSIONS;

    private ChroniclesConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("chronicles");
        ENABLED = b.comment("Chronicles. If false: the system is inert, no data is erased.").define("enabled", true);
        VISIT_CHECK_INTERVAL_TICKS = b.comment("Delay between two checks of visit objectives (ticks)")
                .defineInRange("visit_check_interval_ticks", 20, 5, 200);
        POSSESSION_CHECK_INTERVAL_TICKS = b.comment("Delay between two checks of possession, XP and advancement objectives (ticks)")
                .defineInRange("possession_check_interval_ticks", 20, 5, 200);
        GIVE_STARTER_BOOK = b.comment("Give the Chronicles book on first join").define("give_starter_book", true);
        BOOK_PAGE_SIZE = b.comment("Maximum quests of one chapter sent to the book").defineInRange("book_page_size", 200, 10, 500);
        ACT_DIMENSIONS = b.comment("Entering one of these dimensions unlocks the given Act for the whole team.",
                        "Format: dimension=act or modid:*=act")
                .defineList("act_dimensions", List.of("minecraft:the_nether=2", "ad_astra:*=3", "skyzer_beyond:*=3"),
                        o -> o instanceof String s && s.matches("[a-z0-9_.-]+:([a-z0-9_./-]+|\\*)=[1-3]"));
        b.pop();
    }

    /** Acte ouvert en arrivant dans cette dimension ; 1 : aucun changement. */
    public static int actOf(ResourceLocation dimension) {
        int act = 1;
        for (String s : ACT_DIMENSIONS.get()) {
            int eq = s.indexOf('=');
            String id = s.substring(0, eq);
            if (id.equals(dimension.toString()) || id.equals(dimension.getNamespace() + ":*")) {
                act = Math.max(act, Integer.parseInt(s.substring(eq + 1)));
            }
        }
        return act;
    }

    /** Interrupteur unique du système, relu à chaque appel. */
    public static boolean enabled() {
        try {
            return ENABLED.get();
        } catch (IllegalStateException e) {
            return true; // configuration serveur pas encore chargée
        }
    }
}
