package fr.eriniumgroup.skyzer.messenger.flight;

import fr.eriniumgroup.skyzer.shop.Reservation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Un Messager en vol (état mutable, tenu par {@code MessengerService}). Seule la jambe courante est mémorisée ; la
 * position se calcule par {@link FlightMath#position}. Achat : {@code cargo} = gabarit réservé (créé à la livraison,
 * jamais avant), {@code reservation} sert au remboursement. Vente : {@code cargo} = les objets emportés.
 */
public final class Flight {

    public final UUID id;
    public final FlightKind kind;
    public final UUID terminalId;
    public final UUID owner;
    public final String orderId;
    public final long departTick;
    public final long feeCents;
    public final Waypoint origin;

    public Leg leg;
    public FlightPhase phase;
    public GlobalPos target;
    public List<ItemStack> cargo;
    @Nullable public Reservation reservation;
    public long refundedCents;

    public Flight(UUID id, FlightKind kind, UUID terminalId, UUID owner, String orderId, long departTick, long feeCents,
                  Waypoint origin, Leg leg, GlobalPos target, List<ItemStack> cargo, @Nullable Reservation reservation) {
        this.id = id;
        this.kind = kind;
        this.terminalId = terminalId;
        this.owner = owner;
        this.orderId = orderId;
        this.departTick = departTick;
        this.feeCents = feeCents;
        this.origin = origin;
        this.leg = leg;
        this.phase = leg.kind() == LegKind.OUTBOUND ? FlightPhase.OUTBOUND : FlightPhase.RETURN;
        this.target = target;
        this.cargo = new ArrayList<>(cargo);
        this.reservation = reservation;
    }

    // --- NBT ---

    private static CompoundTag waypoint(Waypoint w) {
        CompoundTag t = new CompoundTag();
        t.putString("Dim", w.dim());
        t.putDouble("X", w.x());
        t.putDouble("Y", w.y());
        t.putDouble("Z", w.z());
        return t;
    }

    private static Waypoint waypoint(CompoundTag t) {
        return new Waypoint(t.getString("Dim"), t.getDouble("X"), t.getDouble("Y"), t.getDouble("Z"));
    }

    static CompoundTag legTag(Leg l) {
        CompoundTag t = new CompoundTag();
        t.putString("Kind", l.kind().name());
        t.put("From", waypoint(l.from()));
        t.put("To", waypoint(l.to()));
        t.putDouble("FromScale", l.fromScale());
        t.putDouble("ToScale", l.toScale());
        t.putLong("Start", l.startTick());
        t.putLong("Duration", l.durationTicks());
        t.putDouble("Distance", l.distance());
        return t;
    }

    static Leg legFrom(CompoundTag t) {
        return new Leg(LegKind.valueOf(t.getString("Kind")), waypoint(t.getCompound("From")), waypoint(t.getCompound("To")),
                t.getDouble("FromScale"), t.getDouble("ToScale"), t.getLong("Start"), t.getLong("Duration"), t.getDouble("Distance"));
    }

    public CompoundTag toTag() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.putString("Kind", kind.name());
        t.putUUID("Terminal", terminalId);
        t.putUUID("Owner", owner);
        t.putString("Order", orderId);
        t.putLong("Depart", departTick);
        t.putLong("Fee", feeCents);
        t.put("Origin", waypoint(origin));
        t.put("Leg", legTag(leg));
        t.putString("Target", target.dimension().location() + "|" + target.pos().asLong());
        t.putLong("Refunded", refundedCents);
        if (reservation != null) {
            t.put("Reservation", reservation.toTag());
        }
        ListTag c = new ListTag();
        // L'achat garde son gabarit dans la réservation : on ne l'écrit pas deux fois.
        if (!(kind == FlightKind.PURCHASE && reservation != null)) {
            cargo.forEach(s -> c.add(s.save(new CompoundTag())));
        }
        t.put("Cargo", c);
        return t;
    }

    @Nullable
    public static Flight fromTag(CompoundTag t) {
        String[] tg = t.getString("Target").split("\\|");
        ResourceLocation dim = tg.length == 2 ? ResourceLocation.tryParse(tg[0]) : null;
        if (dim == null) {
            return null;
        }
        GlobalPos target;
        try {
            target = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(Long.parseLong(tg[1])));
        } catch (NumberFormatException e) {
            return null;
        }
        Reservation r = t.contains("Reservation") ? Reservation.fromTag(t.getCompound("Reservation")) : null;
        List<ItemStack> cargo = new ArrayList<>();
        ListTag c = t.getList("Cargo", Tag.TAG_COMPOUND);
        for (int i = 0; i < c.size(); i++) {
            cargo.add(ItemStack.of(c.getCompound(i)));
        }
        FlightKind kind = FlightKind.valueOf(t.getString("Kind"));
        if (kind == FlightKind.PURCHASE && r != null) {
            cargo = new ArrayList<>(r.goods());
        }
        Flight f = new Flight(t.getUUID("Id"), kind, t.getUUID("Terminal"), t.getUUID("Owner"), t.getString("Order"),
                t.getLong("Depart"), t.getLong("Fee"), waypoint(t.getCompound("Origin")), legFrom(t.getCompound("Leg")),
                target, cargo, r);
        f.refundedCents = t.getLong("Refunded");
        return f;
    }
}
