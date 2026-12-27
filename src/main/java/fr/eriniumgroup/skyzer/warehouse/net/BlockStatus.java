package fr.eriniumgroup.skyzer.warehouse.net;

import java.util.Locale;

/** Ce qui manque à un bloc pour travailler (S3, critère 78). */
public enum BlockStatus {
    OK, NO_DATA, NO_RAIL, OUT_OF_REACH, SECOND_ROBOT;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
