package fr.eriniumgroup.skyzer.space.city;

import fr.eriniumgroup.skyzer.world.WorldFlags;

/** Interrupteur de la Cité Figée (M17). Active par défaut ({@code city.enabled} et {@code space.enabled}). */
public final class City {

    private City() {}

    public static boolean active() {
        return WorldFlags.enabled(WorldFlags.CITY);
    }
}
