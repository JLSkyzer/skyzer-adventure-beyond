package fr.eriniumgroup.skyzer.web;

import net.minecraftforge.common.ForgeConfigSpec;

/** Section {@code web} de {@code skyzer_beyond-client.toml} : réglages client des écrans web (§15). */
public final class WebClientConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.DoubleValue SCALE;

    private WebClientConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("web");
        ENABLED = b.comment("Faux : les écrans du mod affichent le message natif « navigateur indisponible » (essais).")
                .define("enabled", true);
        SCALE = b.comment("Échelle des pages : zoom de page = échelle d'interface de Minecraft x cette valeur.")
                .defineInRange("scale", 1.0, 0.5, 2.0);
        b.pop();
    }
}
