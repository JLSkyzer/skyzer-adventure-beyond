package fr.eriniumgroup.skyzer.crew;

import java.util.Locale;

/** Droits réglables par rang (E3.2). Dissoudre, transmettre et régler les droits restent au seul Capitaine. */
public enum CrewRight {
    OPEN, BUILD, DEPOSIT, WITHDRAW, INVITE, KICK, DOMAIN, MANAGE;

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
