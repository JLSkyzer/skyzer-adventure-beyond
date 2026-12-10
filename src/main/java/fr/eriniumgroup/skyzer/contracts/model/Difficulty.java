package fr.eriniumgroup.skyzer.contracts.model;

import java.util.Locale;

public enum Difficulty {
    EASY, MEDIUM, HARD;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
