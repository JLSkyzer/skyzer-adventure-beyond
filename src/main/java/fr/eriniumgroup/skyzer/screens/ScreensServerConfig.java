package fr.eriniumgroup.skyzer.screens;

import net.minecraftforge.common.ForgeConfigSpec;

/** Section {@code screens} de {@code skyzer_beyond-server.toml}. */
public final class ScreensServerConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED, DEBUG_SUMMARY, LOAD;

    private ScreensServerConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("screens");
        ENABLED = b.comment("If false: the server sends nothing to the out-of-game screens.").define("enabled", true);
        DEBUG_SUMMARY = b.comment("The server provides the Skyzer card of F3 (balance, contracts, Messengers, reputation).")
                .define("debugSummary", true);
        LOAD = b.comment("Every player sees the server load in the player list (TPS, and each world with Ctrl). If false: staff only.")
                .define("showServerLoad", true);
        b.pop();
    }

    public static boolean enabled() {
        return on(ENABLED);
    }

    public static boolean showsLoad() {
        return on(LOAD);
    }

    /** Faux tant que le fichier n'est pas chargé. */
    private static boolean on(ForgeConfigSpec.BooleanValue value) {
        try {
            return value.get();
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static boolean servesSummary() {
        return enabled() && on(DEBUG_SUMMARY);
    }
}
