package fr.eriniumgroup.skyzer.contracts.model;

import java.util.Locale;

public enum Difficulty {
    EASY, MEDIUM, HARD;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Ce que vaut un Contrat rempli au classement. */
    public int points() {
        return ordinal() + 1;
    }
}
