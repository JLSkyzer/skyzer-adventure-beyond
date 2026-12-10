package fr.eriniumgroup.skyzer.screens;

import net.minecraftforge.common.ForgeConfigSpec;

/** Section {@code screens} de {@code skyzer_beyond-server.toml}. */
public final class ScreensServerConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED, DEBUG_SUMMARY;

    private ScreensServerConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("screens");
        ENABLED = b.comment("Faux : le serveur ne sert rien aux écrans hors jeu.").define("enabled", true);
        DEBUG_SUMMARY = b.comment("Le serveur donne la carte Skyzer du F3 (solde, contrats, Messagers, réputation).")
                .define("debugSummary", true);
        b.pop();
    }

    public static boolean servesSummary() {
        try {
            return ENABLED.get() && DEBUG_SUMMARY.get();
        } catch (RuntimeException e) {
            return false;
        }
    }
}
