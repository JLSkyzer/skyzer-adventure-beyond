package fr.eriniumgroup.skyzer.world;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Interrupteurs du contenu de monde ({@code config/skyzer_beyond-world.toml}). Configuration COMMON et non serveur :
 * les recettes conditionnelles la lisent pendant le chargement des datapacks, avant la configuration serveur.
 *
 * <p>Tout est coupé tant que Killian n'a pas validé les structures, les visuels (M13) et le jeu (M14).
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
        GENERATE_RUINS = b.comment("Génère les Ruines skyzéennes dans les chunks neufs (en attente de validation des structures et visuels).")
                .define("ruins.generate", false);
        GENERATE_SAP_GEODES = b.comment("Génère les géodes de Sève ; active aussi la Sève dans la recette de la Borne et la quête de la Sève.",
                        "En attente de validation des visuels.")
                .define("sapGeodes.generate", false);
        AWAKEN_GUARDIANS = b.comment("Les cœurs d'arène réveillent les Gardiens (en attente de validation des visuels).")
                .define("guardians.enabled", false);
        ENABLE_FUSION = b.comment("Recettes d'établi du multiblock de Fusion (en attente de validation des visuels).")
                .define("fusion.enabled", false);
        ENABLE_FAUNA = b.comment("Faune, monture, compagnon et mini-boss : apparitions, recettes et collection de Codex (en attente de validation en jeu).",
                        "Redémarrage nécessaire pour les apparitions naturelles.")
                .define("fauna.enabled", false);
        ENABLE_SPACE = b.comment("Espace (M16) : onglet Équipement spatial, combinaisons lues hors de l'armure, recettes, système Skyzer,",
                        "faune lunaire et météores (en attente de validation des visuels et du jeu). Redémarrage nécessaire.")
                .define("space.enabled", false);
        ENABLE_CITY = b.comment("Cité Figée (M17) : quartiers, ponts, défis, boss final, Contrats, mobs, tempête et Résonance",
                        "(en attente de validation des visuels, des structures et du jeu). Demande aussi space.enabled.")
                .define("city.enabled", false);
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
