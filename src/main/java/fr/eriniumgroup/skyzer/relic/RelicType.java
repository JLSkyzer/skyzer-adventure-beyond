package fr.eriniumgroup.skyzer.relic;

/**
 * Les onze reliques. Chaque valeur est un réglage dont le maximum de plage est le plafond PvP ; une relique sans
 * valeur n'en a pas ({@code NaN}).
 */
public enum RelicType {
    SAP_TALISMAN("sap_talisman", new Value("heal", 1.0, 0, 2)),
    GEAR_BRACER("gear_bracer", new Value("bonus", 0.2, 0, 0.5)),
    BROKEN_ASTROLABE("broken_astrolabe", new Value("factor", 0.5, 0.25, 1)),
    ECHO_CROWN("echo_crown", new Value("health", 4, 0, 8)),
    BRAMBLE_THORN("bramble_thorn", new Value("share", 0.15, 0, 0.3), new Value("max", 3, 0, 6)),
    ROGUE_CORE("rogue_core", new Value("resistance", 0.3, 0, 0.5)),
    HERALD_PLUME("herald_plume", new Value("bonus", 0.1, 0, 0.2)),
    SEVE_LENS("seve_lens"),
    BREATH_PEARL("breath_pearl", new Value("factor", 0.5, 0.25, 1)),
    WANDERER_RING("wanderer_ring", new Value("bonus", 0.15, 0, 0.5)),
    FUSION_RING("fusion_ring", new Value("armor", 2, 0, 4), new Value("toughness", 1, 0, 2));

    /** Valeur réglable : nom, défaut et bornes. */
    public record Value(String name, double def, double min, double max) {
    }

    private final String id;
    private final Value[] values;

    RelicType(String id, Value... values) {
        this.id = id;
        this.values = values;
    }

    public String id() {
        return id;
    }

    public Value[] defs() {
        return values.clone();
    }
}
