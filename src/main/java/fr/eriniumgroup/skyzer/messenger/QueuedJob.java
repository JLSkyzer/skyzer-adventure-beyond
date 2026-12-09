package fr.eriniumgroup.skyzer.messenger;

import fr.eriniumgroup.skyzer.messenger.flight.FlightKind;
import fr.eriniumgroup.skyzer.shop.Reservation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Un voyage en attente d'un Messager libre. Achat : la réservation (prix et port déjà débités). Expédition : la cargaison
 * et la part de frais payée. Une grosse commande donne plusieurs voyages (soute limitée), de même {@code orderId}.
 */
public record QueuedJob(UUID id, FlightKind kind, String orderId, UUID owner, @Nullable Reservation reservation,
                        List<ItemStack> cargo, long feeCents) {

    public QueuedJob {
        cargo = cargo.stream().map(ItemStack::copy).toList();
    }

    /** Les objets du voyage : le gabarit réservé pour un achat, la cargaison pour une expédition. */
    public List<ItemStack> goods() {
        return kind == FlightKind.PURCHASE && reservation != null ? reservation.goods() : cargo;
    }

    public CompoundTag toTag() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.putString("Kind", kind.name());
        t.putString("Order", orderId);
        t.putUUID("Owner", owner);
        t.putLong("Fee", feeCents);
        if (reservation != null) {
            t.put("Reservation", reservation.toTag());
        } else {
            ListTag l = new ListTag();
            cargo.forEach(s -> l.add(s.save(new CompoundTag())));
            t.put("Cargo", l);
        }
        return t;
    }

    public static QueuedJob fromTag(CompoundTag t) {
        List<ItemStack> cargo = new ArrayList<>();
        ListTag l = t.getList("Cargo", Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            cargo.add(ItemStack.of(l.getCompound(i)));
        }
        return new QueuedJob(t.getUUID("Id"), FlightKind.valueOf(t.getString("Kind")), t.getString("Order"), t.getUUID("Owner"),
                t.contains("Reservation") ? Reservation.fromTag(t.getCompound("Reservation")) : null, cargo, t.getLong("Fee"));
    }
}
