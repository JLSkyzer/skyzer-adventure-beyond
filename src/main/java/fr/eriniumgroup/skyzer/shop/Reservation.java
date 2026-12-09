package fr.eriniumgroup.skyzer.shop;

import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.UUID;

/** Achat par terminal : prix et port déjà débités, stock et limite réservés, gabarit des objets à livrer. */
public record Reservation(String orderId, UUID buyer, List<OrderLine> lines, List<ItemStack> goods, long itemsCents,
                          long feeCents) {

    public Reservation {
        lines = List.copyOf(lines);
        goods = goods.stream().map(ItemStack::copy).toList();
    }
}
