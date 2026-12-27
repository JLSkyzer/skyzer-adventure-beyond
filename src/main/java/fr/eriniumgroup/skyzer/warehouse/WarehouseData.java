package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.warehouse.craft.Order;
import fr.eriniumgroup.skyzer.warehouse.journal.Ledger;
import fr.eriniumgroup.skyzer.warehouse.journal.Op;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.porter.Porter;
import fr.eriniumgroup.skyzer.warehouse.trip.Trip;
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
    /** Fabrications demandées, la prioritaire d'abord. */
    final List<Order> orders = new ArrayList<>();
    /** Stocks minimums et objets interdits. */
    final List<Rule> rules = new ArrayList<>();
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
        ListTag made = new ListTag();
        orders.forEach(o -> made.add(o.save()));
        tag.put("Orders", made);
        ListTag set = new ListTag();
        rules.forEach(r -> set.add(r.save()));
        tag.put("Rules", set);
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
