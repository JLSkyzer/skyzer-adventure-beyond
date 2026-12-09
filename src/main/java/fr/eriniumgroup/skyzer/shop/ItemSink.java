package fr.eriniumgroup.skyzer.shop;

import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Destination des objets d'un achat direct : doit dire d'avance si tout rentre, puis tout accepter. */
public interface ItemSink {

    boolean canAccept(List<ItemStack> stacks);

    void accept(List<ItemStack> stacks);
}
