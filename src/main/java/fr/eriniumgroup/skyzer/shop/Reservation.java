package fr.eriniumgroup.skyzer.shop;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Achat par terminal : prix et port déjà débités, stock et limite réservés, gabarit des objets à livrer. */
public record Reservation(String orderId, UUID buyer, List<OrderLine> lines, List<ItemStack> goods, long itemsCents,
                          long feeCents) {

    public Reservation {
        lines = List.copyOf(lines);
        goods = goods.stream().map(ItemStack::copy).toList();
    }

    public CompoundTag toTag() {
        CompoundTag t = new CompoundTag();
        t.putString("Order", orderId);
        t.putUUID("Buyer", buyer);
        t.putLong("Items", itemsCents);
        t.putLong("Fee", feeCents);
        ListTag l = new ListTag();
        lines.forEach(x -> l.add(x.toTag()));
        t.put("Lines", l);
        ListTag g = new ListTag();
        goods.forEach(s -> g.add(s.save(new CompoundTag())));
        t.put("Goods", g);
        return t;
    }

    public static Reservation fromTag(CompoundTag t) {
        List<OrderLine> lines = new ArrayList<>();
        ListTag l = t.getList("Lines", Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            lines.add(OrderLine.fromTag(l.getCompound(i)));
        }
        List<ItemStack> goods = new ArrayList<>();
        ListTag g = t.getList("Goods", Tag.TAG_COMPOUND);
        for (int i = 0; i < g.size(); i++) {
            goods.add(ItemStack.of(g.getCompound(i)));
        }
        return new Reservation(t.getString("Order"), t.getUUID("Buyer"), lines, goods, t.getLong("Items"), t.getLong("Fee"));
    }
}
