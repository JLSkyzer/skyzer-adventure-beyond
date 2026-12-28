package fr.eriniumgroup.skyzer.core.tracking;

import net.minecraft.world.item.ItemStack;

/**
 * Nombre d'objets réellement sortis du four. L'événement de Forge porte la pile affichée : vidée en plusieurs fois,
 * elle serait comptée en entier à chaque passage. Un four de mod qui a sa propre case garde le compte de l'événement.
 */
public final class SmeltedCount {

    private static final ThreadLocal<Integer> REMOVED = new ThreadLocal<>();

    private SmeltedCount() {}

    public static void begin(int removed) {
        REMOVED.set(removed);
    }

    public static void end() {
        REMOVED.remove();
    }

    /** À appeler pendant l'événement de cuisson. */
    public static int of(ItemStack stack) {
        Integer removed = REMOVED.get();
        return removed == null ? stack.getCount() : Math.min(stack.getCount(), removed);
    }
}
