package fr.eriniumgroup.skyzer.web;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;
import java.util.List;

/** Contrôles des menus hybrides. */
public final class HybridMenus {

    private HybridMenus() {}

    /** Cases dont la position n'est dans aucune zone (vide si {@code m} n'est pas hybride) : une case hors zone serait invisible. */
    public static List<Slot> uncoveredSlots(AbstractContainerMenu m) {
        List<Slot> out = new ArrayList<>();
        if (m instanceof HybridMenu h) {
            for (Slot s : m.slots) {
                if (h.zones().stream().noneMatch(z -> z.contains(s.x, s.y))) {
                    out.add(s);
                }
            }
        }
        return out;
    }
}
