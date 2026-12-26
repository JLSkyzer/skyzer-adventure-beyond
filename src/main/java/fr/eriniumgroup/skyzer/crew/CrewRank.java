package fr.eriniumgroup.skyzer.crew;

import java.util.Locale;

/** Rangs d'un Équipage, du plus bas au plus haut. */
public enum CrewRank {
    RECRUIT, MEMBER, SECOND, CAPTAIN;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean above(CrewRank other) {
        return ordinal() > other.ordinal();
    }

    public boolean atLeast(CrewRank other) {
        return ordinal() >= other.ordinal();
    }

    /** {@code null} si l'identifiant est inconnu. */
    public static CrewRank byId(String id) {
        for (CrewRank r : values()) {
            if (r.id().equals(id)) {
                return r;
            }
        }
        return null;
    }
}
