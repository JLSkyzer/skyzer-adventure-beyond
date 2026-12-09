package fr.eriniumgroup.skyzer.shop;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/** Entrée de l'historique « Mes commandes » (achat ou vente). Montants en centimes. */
public record OrderRecord(String id, long epochMillis, OrderChannel channel, boolean sale, List<OrderLine> lines,
                          long totalCents, long feeCents, OrderStatus status) {

    public OrderRecord {
        lines = List.copyOf(lines);
    }

    public OrderRecord withStatus(OrderStatus s) {
        return new OrderRecord(id, epochMillis, channel, sale, lines, totalCents, feeCents, s);
    }

    public CompoundTag toTag() {
        CompoundTag t = new CompoundTag();
        t.putString("Id", id);
        t.putLong("At", epochMillis);
        t.putString("Channel", channel.name());
        t.putBoolean("Sale", sale);
        t.putLong("Total", totalCents);
        t.putLong("Fee", feeCents);
        t.putString("Status", status.name());
        ListTag l = new ListTag();
        lines.forEach(x -> l.add(x.toTag()));
        t.put("Lines", l);
        return t;
    }

    public static OrderRecord fromTag(CompoundTag t) {
        List<OrderLine> lines = new ArrayList<>();
        ListTag l = t.getList("Lines", Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            lines.add(OrderLine.fromTag(l.getCompound(i)));
        }
        return new OrderRecord(t.getString("Id"), t.getLong("At"), enumOr(OrderChannel.class, t.getString("Channel"), OrderChannel.COMPTOIR),
                t.getBoolean("Sale"), lines, t.getLong("Total"), t.getLong("Fee"),
                enumOr(OrderStatus.class, t.getString("Status"), OrderStatus.DELIVERED));
    }

    private static <E extends Enum<E>> E enumOr(Class<E> c, String name, E def) {
        try {
            return Enum.valueOf(c, name);
        } catch (IllegalArgumentException e) {
            return def;
        }
    }
}
