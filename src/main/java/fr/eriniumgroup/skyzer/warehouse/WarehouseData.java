package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.warehouse.craft.Order;
import fr.eriniumgroup.skyzer.warehouse.journal.Ledger;
import fr.eriniumgroup.skyzer.warehouse.journal.Op;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.porter.Porter;
import fr.eriniumgroup.skyzer.warehouse.trip.Delivery;
import fr.eriniumgroup.skyzer.warehouse.trip.Trip;
import fr.eriniumgroup.skyzer.warehouse.remote.Link;
import fr.eriniumgroup.skyzer.warehouse.remote.Memory;
import fr.eriniumgroup.skyzer.warehouse.remote.Pending;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongSupplier;

/**
 * Tout ce qui est en transit : robots, soutes, tournées, et le registre qui les réconcilie avec les blocs après un arrêt
 * brutal. Fichier {@code warehouse.dat}.
 */
public final class WarehouseData extends SavedData {

    final Map<UUID, Porter> porters = new LinkedHashMap<>();
    /** Demandes en attente d'un robot, la plus ancienne d'abord. */
    final List<Trip> queue = new ArrayList<>();
    /** Objets posés pour un Contrat, à remettre à son joueur. */
    final List<Delivery> deliveries = new ArrayList<>();
    /** Fabrications demandées, la prioritaire d'abord. */
    final List<Order> orders = new ArrayList<>();
    /** Stocks minimums et objets interdits. */
    final List<Rule> rules = new ArrayList<>();
    /** Puces, par identifiant. */
    final Map<UUID, Link> links = new LinkedHashMap<>();
    /** Dernier état connu, par Terminal d'enregistrement. */
    final Map<UUID, Memory> memories = new LinkedHashMap<>();
    final List<Pending> pending = new ArrayList<>();
    /** Terminaux distants posés quelque part, chargés ou non, et l'identifiant de leur puce. */
    final Map<UUID, UUID> remotes = new java.util.LinkedHashMap<>();
    Ledger<ItemKey> ledger = new Ledger<>(ThreadLocalRandom.current().nextLong());
    LongSupplier clock = () -> 0;

    static WarehouseData load(CompoundTag tag) {
        WarehouseData d = new WarehouseData();
        Map<Long, Long> sessions = new LinkedHashMap<>();
        for (Tag t : tag.getList("Sessions", Tag.TAG_COMPOUND)) {
            sessions.put(((CompoundTag) t).getLong("S"), ((CompoundTag) t).getLong("N"));
        }
        List<Op<ItemKey>> ops = new ArrayList<>();
        for (Tag t : tag.getList("Ops", Tag.TAG_COMPOUND)) {
            Op<ItemKey> op = WarehouseBlockEntity.loadOp((CompoundTag) t, ((CompoundTag) t).getUUID("Store"));
            if (op != null) {
                ops.add(op);
            }
        }
        d.ledger = Ledger.restore(ThreadLocalRandom.current().nextLong(), sessions, ops);
        for (Tag t : tag.getList("Porters", Tag.TAG_COMPOUND)) {
            Porter p = Porter.load((CompoundTag) t);
            d.porters.put(p.id, p);
        }
        for (Tag t : tag.getList("Queue", Tag.TAG_COMPOUND)) {
            d.queue.add(Trip.load((CompoundTag) t));
        }
        for (Tag t : tag.getList("Deliveries", Tag.TAG_COMPOUND)) {
            Delivery x = Delivery.load((CompoundTag) t);
            if (x != null) {
                d.deliveries.add(x);
            }
        }
        for (Tag t : tag.getList("Orders", Tag.TAG_COMPOUND)) {
            Order o = Order.load((CompoundTag) t);
            if (o != null) {
                d.orders.add(o);
            }
        }
        for (Tag t : tag.getList("Rules", Tag.TAG_COMPOUND)) {
            Rule r = Rule.load((CompoundTag) t);
            if (r != null) {
                d.rules.add(r);
            }
        }
        for (Tag t : tag.getList("Links", Tag.TAG_COMPOUND)) {
            Link l = Link.load((CompoundTag) t);
            if (l != null) {
                d.links.put(l.id(), l);
            }
        }
        for (Tag t : tag.getList("Memories", Tag.TAG_COMPOUND)) {
            d.memories.put(((CompoundTag) t).getUUID("Store"), Memory.load((CompoundTag) t));
        }
        for (Tag t : tag.getList("Pending", Tag.TAG_COMPOUND)) {
            Pending p = Pending.load((CompoundTag) t);
            if (p != null) {
                d.pending.add(p);
            }
        }
        for (Tag t : tag.getList("Remotes", Tag.TAG_COMPOUND)) {
            d.remotes.put(((CompoundTag) t).getUUID("Remote"), ((CompoundTag) t).getUUID("Chip"));
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        long now = clock.getAsLong();
        ListTag sessions = new ListTag();
        ledger.sessions().forEach((s, n) -> {
            CompoundTag t = new CompoundTag();
            t.putLong("S", s);
            t.putLong("N", n);
            sessions.add(t);
        });
        tag.put("Sessions", sessions);
        ListTag ops = new ListTag();
        for (Op<ItemKey> op : ledger.live()) {
            CompoundTag t = WarehouseBlockEntity.saveOp(op);
            t.putUUID("Store", op.store());
            ops.add(t);
        }
        tag.put("Ops", ops);
        ListTag ps = new ListTag();
        porters.values().forEach(p -> ps.add(p.save(now)));
        tag.put("Porters", ps);
        ListTag q = new ListTag();
        queue.forEach(t -> q.add(t.save()));
        tag.put("Queue", q);
        ListTag given = new ListTag();
        deliveries.forEach(x -> given.add(x.save()));
        tag.put("Deliveries", given);
        ListTag made = new ListTag();
        orders.forEach(o -> made.add(o.save()));
        tag.put("Orders", made);
        ListTag set = new ListTag();
        rules.forEach(r -> set.add(r.save()));
        tag.put("Rules", set);
        ListTag chips = new ListTag();
        links.values().forEach(l -> chips.add(l.save()));
        tag.put("Links", chips);
        ListTag known = new ListTag();
        memories.forEach((s, m) -> {
            CompoundTag t = m.save();
            t.putUUID("Store", s);
            known.add(t);
        });
        tag.put("Memories", known);
        ListTag wait = new ListTag();
        pending.forEach(p -> wait.add(p.save()));
        tag.put("Pending", wait);
        ListTag far = new ListTag();
        remotes.forEach((r, chip) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("Remote", r);
            t.putUUID("Chip", chip);
            far.add(t);
        });
        tag.put("Remotes", far);
        return tag;
    }

    /** {@code SkyzerData} appelle {@code setDirty(false)} juste après une écriture réussie, dans le même tick. */
    @Override
    public void setDirty(boolean dirty) {
        if (!dirty) {
            ledger.written();
        }
        super.setDirty(dirty);
    }
}
