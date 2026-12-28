package fr.eriniumgroup.skyzer.warehouse.garage;

import net.minecraft.util.StringRepresentable;

/** Gyrophare du Garage : éteint tant que tout va bien. */
public enum Beacon implements StringRepresentable {
    OFF,
    /** Des demandes attendent un Porteur libre. */
    WAITING,
    /** Son Porteur est bloqué. */
    STUCK;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
