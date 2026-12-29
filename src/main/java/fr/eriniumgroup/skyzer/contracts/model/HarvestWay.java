package fr.eriniumgroup.skyzer.contracts.model;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Ce qui fait avancer un Contrat de récolte sur un objet donné. */
public enum HarvestWay {
    CROP, MOB, FISHING, CRAFT, COOK;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** « crop,mob » : la forme gardée dans la sauvegarde. */
    public static String encode(Set<HarvestWay> ways) {
        return ways.stream().sorted().map(HarvestWay::id).collect(Collectors.joining(","));
    }

    /** Un nom inconnu est ignoré. */
    public static Set<HarvestWay> decode(String text) {
        EnumSet<HarvestWay> out = EnumSet.noneOf(HarvestWay.class);
        for (HarvestWay w : values()) {
            for (String part : text.split(",")) {
                if (part.equals(w.id())) {
                    out.add(w);
                }
            }
        }
        return out;
    }

    /** Suffixe du libellé : on fabrique ou on cuit ce qu'aucune culture ni bête ne donne, même si la pêche en rend parfois (une canne). */
    public static String verb(Set<HarvestWay> ways) {
        if (ways.contains(CROP) || ways.contains(MOB)) {
            return "harvest";
        }
        return ways.contains(CRAFT) ? "craft" : ways.contains(COOK) ? "cook" : "harvest";
    }
}
