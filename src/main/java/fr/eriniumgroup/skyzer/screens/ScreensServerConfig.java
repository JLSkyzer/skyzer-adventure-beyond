package fr.eriniumgroup.skyzer.screens;

import net.minecraftforge.common.ForgeConfigSpec;

/** Section {@code screens} de {@code skyzer_beyond-server.toml}. */
public final class ScreensServerConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED, DEBUG_SUMMARY;

    private ScreensServerConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("screens");
        ENABLED = b.comment("If false: the server sends nothing to the out-of-game screens.").define("enabled", true);
        DEBUG_SUMMARY = b.comment("The server provides the Skyzer card of F3 (balance, contracts, Messengers, reputation).")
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
