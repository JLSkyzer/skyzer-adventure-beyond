package fr.eriniumgroup.skyzer.chronicles.objective;

/** Les types d'objectif (§10.2) et leur nom en JSON. */
public enum ObjectiveType {
    ITEM("item"),
    CRAFT("craft"),
    KILL("kill"),
    VISIT_BIOME("visit_biome"),
    VISIT_DIMENSION("visit_dimension"),
    VISIT_STRUCTURE("visit_structure"),
    PLACE("place"),
    BREAK("break"),
    ADVANCEMENT("advancement"),
    XP_LEVEL("xp_level"),
    CHECKBOX("checkbox"),
    COMMAND("command"),
    EVENT("event"),
    FLUID("fluid"),
    ENERGY("energy"),
    ZONE("zone"),
    STAT("stat");

    private final String serializedName;

    ObjectiveType(String serializedName) {
        this.serializedName = serializedName;
    }

    public String serializedName() {
        return serializedName;
    }
}
