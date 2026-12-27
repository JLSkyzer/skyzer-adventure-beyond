package fr.eriniumgroup.skyzer.warehouse.sort;

import java.util.Locale;

/** Familles d'objets : une par couloir. L'ordre départage deux familles aussi demandées l'une que l'autre. */
public enum Family {
    ORES, BUILDING, NATURE, FOOD, TOOLS, MACHINES, MAGIC, OTHER;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** {@code null} si ce nom n'est pas une famille. */
    @javax.annotation.Nullable
    public static Family byId(String id) {
        for (Family f : values()) {
            if (f.id().equals(id)) {
                return f;
            }
        }
        return null;
    }
}
