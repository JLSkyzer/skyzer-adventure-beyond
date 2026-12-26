package fr.eriniumgroup.skyzer.domain;

import javax.annotation.Nullable;
import java.util.Locale;

/** À qui une action est ouverte. Le propriétaire (ou le Capitaine) peut toujours tout. */
public enum AccessLevel {
    NOBODY, MEMBERS, ALLIES, EVERYONE;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    @Nullable
    public static AccessLevel byId(String id) {
        for (AccessLevel l : values()) {
            if (l.id().equals(id)) {
                return l;
            }
        }
        return null;
    }
}
