package fr.eriniumgroup.skyzer.space.equipment;

/** Ce que les autres voient : la combinaison de l'Équipement, ou l'armure. */
public enum Appearance {
    SUIT, ARMOR;

    public static Appearance byName(String name) {
        return ARMOR.name().equals(name) ? ARMOR : SUIT;
    }
}
