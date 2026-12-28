package fr.eriniumgroup.skyzer.crew;

import java.util.Locale;

/** Droits réglables par rang (E3.2). Dissoudre, transmettre et régler les droits restent au seul Capitaine. */
public enum CrewRight {
    OPEN, BUILD, DEPOSIT, WITHDRAW, INVITE, KICK, DOMAIN, MANAGE,
    // enregistrés par leur rang dans cette liste : n'ajouter qu'à la fin
    WAREHOUSE_SEE, WAREHOUSE_DEPOSIT, WAREHOUSE_TAKE, WAREHOUSE_CRAFT, WAREHOUSE_MANAGE;

    /** Droits d'Entrepôt (S11), ajoutés après les premiers Équipages. */
    public static final java.util.Set<CrewRight> WAREHOUSE = java.util.Collections.unmodifiableSet(java.util.EnumSet.range(WAREHOUSE_SEE, WAREHOUSE_MANAGE));

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static CrewRight byId(String id) {
        for (CrewRight r : values()) {
            if (r.id().equals(id)) {
                return r;
            }
        }
        return null;
    }
}
