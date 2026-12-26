package fr.eriniumgroup.skyzer.domain;

import javax.annotation.Nullable;
import java.util.Locale;

/** Ce qu'un étranger peut vouloir faire dans un Domaine (E5.4). */
public enum DomainAction {
    /** Casser, poser, déverser, allumer. */
    BUILD,
    /** Portes, leviers, machines sans inventaire. */
    INTERACT,
    /** Tout ce qui contient des objets. */
    CONTAINER,
    /** Animaux, villageois, cadres, véhicules. */
    ENTITY,
    /** Potion jetée, œuf, objet lancé ou utilisé sur place. */
    ITEM;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    @Nullable
    public static DomainAction byId(String id) {
        for (DomainAction a : values()) {
            if (a.id().equals(id)) {
                return a;
            }
        }
        return null;
    }
}
