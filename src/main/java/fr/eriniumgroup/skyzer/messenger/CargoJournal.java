package fr.eriniumgroup.skyzer.messenger;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.messenger.terminal.AbstractTerminalBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.journal.Ledger;
import fr.eriniumgroup.skyzer.warehouse.journal.Op;
import fr.eriniumgroup.skyzer.warehouse.journal.OpId;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Ce qui passe entre le tampon d'un terminal (écrit avec son chunk) et les Messagers (écrits dans leur fichier). Les deux
 * n'arrivent pas sur le disque au même instant : après un arrêt brutal, ce registre dit au terminal quoi refaire ou
 * défaire, comme celui des robots de l'Entrepôt ({@link Ledger}).
 */
public final class CargoJournal {

    /** Le temps qu'un chunk remis à Minecraft soit sûrement écrit, en ticks. */
    private static final int PERSIST_DELAY = 1200;

    private record Persisting(UUID store, Set<OpId> ops, long at) {}

    private Ledger<ItemKey> ledger = new Ledger<>(ThreadLocalRandom.current().nextLong());
    private final ArrayDeque<Persisting> persisting = new ArrayDeque<>();

    /** Des objets viennent de sortir du tampon ({@code sign} -1) ou d'y entrer (+1). */
    public void moved(AbstractTerminalBlockEntity be, List<ItemStack> goods, int sign) {
        Map<ItemKey, Long> counts = new LinkedHashMap<>();
        for (ItemStack s : goods) {
            if (!s.isEmpty()) {
                counts.merge(ItemKey.of(s), (long) s.getCount(), Long::sum);
            }
        }
        counts.forEach((k, n) -> be.log().add(ledger.begin(be.terminalId(), k, sign * n)));
        be.setChanged();
    }

    /** Un terminal vient d'être chargé. @return ce que son tampon n'a pas pu reprendre */
    List<ItemStack> reconcile(AbstractTerminalBlockEntity be) {
        List<ItemStack> spare = new ArrayList<>();
        for (Op<ItemKey> op : ledger.orphans(be.log())) {
            warn("undoing", op, be);
            settle(be, op.key(), -op.delta(), spare);
            be.log().remove(op.id());
        }
        for (Op<ItemKey> op : ledger.missing(be.terminalId(), be.log())) {
            warn("replaying", op, be);
            settle(be, op.key(), op.delta(), spare);
            be.log().add(op);
        }
        return spare;
    }

    private static void warn(String what, Op<ItemKey> op, AbstractTerminalBlockEntity be) {
        SkyzerBeyond.LOGGER.warn("[skyzer_beyond] terminal at {}: {} {} x{}", be.getBlockPos(), what, op.key(), op.delta());
    }

    private static void settle(AbstractTerminalBlockEntity be, ItemKey key, long delta, List<ItemStack> spare) {
        if (delta < 0) {
            be.removeGoods(key, -delta);
        }
        for (long left = delta; left > 0; left -= key.maxStack()) {
            ItemStack rest = be.insertDelivery(key.stack(left));
            if (!rest.isEmpty()) {
                spare.add(rest);
            }
        }
        be.setChanged();
    }

    /** Un chunk vient d'être remis à l'écriture, avec les mouvements déjà faits par ses terminaux. */
    void chunkSaved(LevelChunk chunk, long now) {
        for (BlockEntity e : chunk.getBlockEntities().values()) {
            if (e instanceof AbstractTerminalBlockEntity be && !be.log().ids().isEmpty()) {
                persisting.add(new Persisting(be.terminalId(), be.log().ids(), now + PERSIST_DELAY));
                be.log().prune(ledger);
            }
        }
    }

    /** @return vrai si le registre a changé */
    boolean tick(long now) {
        boolean changed = false;
        while (!persisting.isEmpty() && persisting.peek().at() <= now) {
            Persisting p = persisting.poll();
            changed |= ledger.persisted(p.store(), p.ops());
        }
        return changed;
    }

    boolean drop(UUID terminal) {
        return ledger.dropStore(terminal);
    }

    void written() {
        ledger.written();
    }

    void save(CompoundTag tag) {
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
    }

    void load(CompoundTag tag) {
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
        ledger = Ledger.restore(ThreadLocalRandom.current().nextLong(), sessions, ops);
    }
}
