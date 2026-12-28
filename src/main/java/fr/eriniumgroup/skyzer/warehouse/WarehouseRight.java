package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.crew.CrewRight;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** Ce qu'on peut faire dans un Entrepôt (S11). Dans un Équipage, chacun est un droit du rang. */
public enum WarehouseRight {
    SEE(CrewRight.WAREHOUSE_SEE),
    DEPOSIT(CrewRight.WAREHOUSE_DEPOSIT),
    TAKE(CrewRight.WAREHOUSE_TAKE),
    CRAFT(CrewRight.WAREHOUSE_CRAFT),
    /** Cartes, ports, puces, racks, minimums, zones et liste blanche. */
    MANAGE(CrewRight.WAREHOUSE_MANAGE);

    private final CrewRight rank;

    WarehouseRight(CrewRight rank) {
        this.rank = rank;
    }

    public CrewRight rank() {
        return rank;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    @Nullable
    public static WarehouseRight byId(String id) {
        for (WarehouseRight r : values()) {
            if (r.id().equals(id)) {
                return r;
            }
        }
        return null;
    }
}
