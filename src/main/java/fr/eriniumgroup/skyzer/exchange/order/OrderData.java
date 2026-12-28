package fr.eriniumgroup.skyzer.exchange.order;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Ordres d'achat ouverts. Une ligne dont l'objet a disparu avec un mod garde son argent et reste annulable. */
public final class OrderData extends SavedData {

    private final Map<UUID, BuyOrder> orders = new LinkedHashMap<>();

    public static OrderData get(MinecraftServer server) {
        return SkyzerData.getDoubled(server, "skyzer_beyond_exchange_orders", OrderData::load, OrderData::new, OrderData::new);
    }

    public BuyOrder get(UUID id) {
        return orders.get(id);
    }

    public List<BuyOrder> all() {
        return List.copyOf(orders.values());
    }

    public void put(BuyOrder o) {
        orders.put(o.id(), o);
        setDirty();
    }

    public void remove(UUID id) {
        if (orders.remove(id) != null) {
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (BuyOrder o : orders.values()) {
            CompoundTag c = new CompoundTag();
            c.putUUID("Id", o.id());
            c.putUUID("Buyer", o.buyer());
            c.putString("BuyerName", o.buyerName());
            c.put("Item", o.template().save(new CompoundTag()));
            c.putBoolean("MatchNbt", o.matchNbt());
            c.putInt("Quantity", o.quantity());
            c.putInt("Remaining", o.remaining());
            c.putLong("Unit", o.unitPriceCents());
            c.putLong("Held", o.heldCents());
            c.putLong("Created", o.createdAt());
            c.putLong("Expires", o.expiresAt());
            if (o.mailId() != null) {
                c.putUUID("Mail", o.mailId());
            }
            list.add(c);
        }
        tag.put("Orders", list);
        return tag;
    }

    public static OrderData load(CompoundTag tag) {
        OrderData d = new OrderData();
        for (Tag t : tag.getList("Orders", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            BuyOrder o = new BuyOrder(c.getUUID("Id"), c.getUUID("Buyer"), c.getString("BuyerName"),
                    ItemStack.of(c.getCompound("Item")), c.getBoolean("MatchNbt"), c.getInt("Quantity"),
                    c.getInt("Remaining"), c.getLong("Unit"), c.getLong("Held"), c.getLong("Created"),
                    c.getLong("Expires"), c.hasUUID("Mail") ? c.getUUID("Mail") : null);
            d.orders.put(o.id(), o);
        }
        return d;
    }
}
