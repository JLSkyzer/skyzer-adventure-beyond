package fr.eriniumgroup.skyzer.contracts.model;

import java.util.Locale;

public enum TargetKind {
    ITEM, ENTITY, BIOME, DIMENSION, STRUCTURE;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
