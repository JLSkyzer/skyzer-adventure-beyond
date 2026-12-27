package fr.eriniumgroup.skyzer.core.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Fichier {@code skyzer_beyond-client.toml}. Enregistrée par {@code WebSetup} (M0b), qui y ajoute la première section
 * ({@code web}) : pas de fichier client vide.
 */
public final class SkyzerClientConfig {

    public static final ForgeConfigSpec SPEC;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        fr.eriniumgroup.skyzer.web.WebClientConfig.define(b);
        fr.eriniumgroup.skyzer.screens.ScreensClientConfig.define(b);
        fr.eriniumgroup.skyzer.warehouse.WarehouseClientConfig.define(b);
        SPEC = b.build();
    }

    private SkyzerClientConfig() {}
}
