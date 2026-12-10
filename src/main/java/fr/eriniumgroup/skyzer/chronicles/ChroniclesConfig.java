package fr.eriniumgroup.skyzer.chronicles;

import net.minecraftforge.common.ForgeConfigSpec;

/** Section {@code chronicles} de la configuration serveur (§15). */
public final class ChroniclesConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.IntValue VISIT_CHECK_INTERVAL_TICKS;
    public static ForgeConfigSpec.IntValue POSSESSION_CHECK_INTERVAL_TICKS;
    public static ForgeConfigSpec.BooleanValue GIVE_STARTER_BOOK;
    public static ForgeConfigSpec.IntValue BOOK_PAGE_SIZE;

    private ChroniclesConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("chronicles");
        ENABLED = b.comment("Chroniques. À false : système inerte, aucune donnée effacée.").define("enabled", true);
        VISIT_CHECK_INTERVAL_TICKS = b.comment("Délai entre deux contrôles des objectifs de visite (ticks)")
                .defineInRange("visit_check_interval_ticks", 20, 5, 200);
        POSSESSION_CHECK_INTERVAL_TICKS = b.comment("Délai entre deux contrôles des objectifs possession, XP et progrès (ticks)")
                .defineInRange("possession_check_interval_ticks", 20, 5, 200);
        GIVE_STARTER_BOOK = b.comment("Donner le livre des Chroniques à la première entrée").define("give_starter_book", true);
        BOOK_PAGE_SIZE = b.comment("Quêtes maximum d'un chapitre envoyées au livre").defineInRange("book_page_size", 200, 10, 500);
        b.pop();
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
