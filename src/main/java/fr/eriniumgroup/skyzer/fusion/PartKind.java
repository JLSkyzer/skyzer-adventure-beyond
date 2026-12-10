package fr.eriniumgroup.skyzer.fusion;

/** Rôle d'un bloc dans la structure de Fusion. */
public enum PartKind {
    CORE, CASING, FRAME, MANA_PORT, ENERGY_PORT, KINETIC_PORT, ITEM_PORT, AIR, OTHER;

    public boolean isPort() {
        return this == MANA_PORT || this == ENERGY_PORT || this == KINETIC_PORT || this == ITEM_PORT;
    }
}
