package fr.eriniumgroup.skyzer.core.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Fichier {@code skyzer_beyond-client.toml}. Créée ici mais enregistrée par M0b, qui y ajoute la première section
 * ({@code web}) : pas de fichier client vide.
 */
public final class SkyzerClientConfig {

    public static final ForgeConfigSpec SPEC;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        SPEC = b.build();
    }

    private SkyzerClientConfig() {}
}
