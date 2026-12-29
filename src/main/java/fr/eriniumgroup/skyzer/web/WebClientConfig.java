package fr.eriniumgroup.skyzer.web;

import net.minecraftforge.common.ForgeConfigSpec;

/** Section {@code web} de {@code skyzer_beyond-client.toml} : réglages client des écrans web (§15). */
public final class WebClientConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.DoubleValue SCALE;

    private WebClientConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("web");
        ENABLED = b.comment("If false: the mod's screens show the native 'browser unavailable' message (testing).")
                .define("enabled", true);
        SCALE = b.comment("Page scale: size of the pages, 1 = they fill the window.")
                .defineInRange("scale", 1.0, 0.5, 1.25);
        b.pop();
    }
}
