package fr.eriniumgroup.skyzer.world;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Interrupteurs du contenu de monde ({@code config/skyzer_beyond-world.toml}). Configuration COMMON et non serveur :
 * les recettes conditionnelles la lisent pendant le chargement des datapacks, avant la configuration serveur.
 *
 * <p>Tout est coupé tant que Killian n'a pas validé les structures et les visuels (M13).
 */
public final class WorldFlags {

    /** Valeur du champ {@code gate} d'une structure et du champ {@code content} de la condition de recette. */
    public static final String RUINS = "ruins";
    public static final String SAP_GEODES = "sap_geodes";
    public static final String GUARDIANS = "guardians";
    public static final String FUSION = "fusion";

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue GENERATE_RUINS;
    public static final ForgeConfigSpec.BooleanValue GENERATE_SAP_GEODES;
    public static final ForgeConfigSpec.BooleanValue AWAKEN_GUARDIANS;
    public static final ForgeConfigSpec.BooleanValue ENABLE_FUSION;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        GENERATE_RUINS = b.comment("Génère les Ruines skyzéennes dans les chunks neufs (en attente de validation des structures et visuels).")
                .define("ruins.generate", false);
        GENERATE_SAP_GEODES = b.comment("Génère les géodes de Sève ; active aussi la Sève dans la recette de la Borne et la quête de la Sève.",
                        "En attente de validation des visuels.")
                .define("sapGeodes.generate", false);
        AWAKEN_GUARDIANS = b.comment("Les cœurs d'arène réveillent les Gardiens (en attente de validation des visuels).")
                .define("guardians.enabled", false);
        ENABLE_FUSION = b.comment("Recettes d'établi du multiblock de Fusion (en attente de validation des visuels).")
                .define("fusion.enabled", false);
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
                default -> false;
            };
        } catch (IllegalStateException e) {
            return false;
        }
    }
}
