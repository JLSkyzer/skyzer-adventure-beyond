package fr.eriniumgroup.skyzer.world;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Interrupteurs du contenu de monde ({@code config/skyzer_beyond-world.toml}). Configuration COMMON et non serveur :
 * les recettes conditionnelles la lisent pendant le chargement des datapacks, avant la configuration serveur.
 *
 * <p>Tout est actif par défaut (validé par Killian le 2026-12-11). Un fichier déjà écrit garde ses valeurs.
 */
public final class WorldFlags {

    /** Valeur du champ {@code gate} d'une structure et du champ {@code content} de la condition de recette. */
    public static final String RUINS = "ruins";
    public static final String SAP_GEODES = "sap_geodes";
    public static final String GUARDIANS = "guardians";
    public static final String FUSION = "fusion";
    public static final String FAUNA = "fauna";
    public static final String SPACE = "space";
    public static final String CITY = "city";

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue GENERATE_RUINS;
    public static final ForgeConfigSpec.BooleanValue GENERATE_SAP_GEODES;
    public static final ForgeConfigSpec.BooleanValue AWAKEN_GUARDIANS;
    public static final ForgeConfigSpec.BooleanValue ENABLE_FUSION;
    public static final ForgeConfigSpec.BooleanValue ENABLE_FAUNA;
    public static final ForgeConfigSpec.BooleanValue ENABLE_SPACE;
    public static final ForgeConfigSpec.BooleanValue ENABLE_CITY;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        GENERATE_RUINS = b.comment("Generates Skyzer Ruins in new chunks.")
                .define("ruins.generate", true);
        GENERATE_SAP_GEODES = b.comment("Generates Sap geodes; also enables Sap in the Network Terminal recipe and the Sap quest.")
                .define("sapGeodes.generate", true);
        AWAKEN_GUARDIANS = b.comment("Arena cores awaken the Guardians.")
                .define("guardians.enabled", true);
        ENABLE_FUSION = b.comment("Crafting table recipes of the Fusion multiblock.")
                .define("fusion.enabled", true);
        ENABLE_FAUNA = b.comment("Fauna, mount, companion and mini-bosses: spawns, recipes and Codex collection.",
                        "Restart required for natural spawns.")
                .define("fauna.enabled", true);
        ENABLE_SPACE = b.comment("Space (M16): Space Equipment tab, suits read outside the armor slots, recipes, Skyzer system,",
                        "lunar fauna and meteors. Restart required.")
                .define("space.enabled", true);
        ENABLE_CITY = b.comment("Frozen City (M17): quarters, bridges, challenges, final boss, Contracts, mobs, storm and Resonance.",
                        "Also requires space.enabled.")
                .define("city.enabled", true);
        SPEC = b.build();
    }

    private WorldFlags() {}

    /** Contenu actif ? Un nom inconnu ou une configuration pas encore chargée répondent non. */
    public static boolean enabled(String content) {
        try {
            return switch (content) {
                case RUINS -> GENERATE_RUINS.get();
                case SAP_GEODES -> GENERATE_SAP_GEODES.get();
                case GUARDIANS -> AWAKEN_GUARDIANS.get();
                case FUSION -> ENABLE_FUSION.get();
                case FAUNA -> ENABLE_FAUNA.get();
                case SPACE -> ENABLE_SPACE.get();
                case CITY -> ENABLE_CITY.get() && ENABLE_SPACE.get();
                default -> false;
            };
        } catch (IllegalStateException e) {
            return false;
        }
    }
}
