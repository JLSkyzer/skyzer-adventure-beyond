package fr.eriniumgroup.skyzer.warehouse.porter;

/** Façon de passer d'une image clé à la suivante. */
public enum Ease {
    /** Départ et arrivée en douceur : pivot, mât, bras. */
    SMOOTH,
    /** Accélère, tient sa vitesse, freine : roulage. */
    ROLL
}
