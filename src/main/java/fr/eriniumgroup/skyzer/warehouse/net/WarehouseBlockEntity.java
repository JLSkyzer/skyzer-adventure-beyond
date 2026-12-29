package fr.eriniumgroup.skyzer.warehouse.net;

import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.journal.Op;
import fr.eriniumgroup.skyzer.warehouse.journal.OpId;
import fr.eriniumgroup.skyzer.warehouse.journal.StoreLog;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Bloc de l'Entrepôt servi par un robot : un identifiant, un contenu, et le journal des mouvements déjà appliqués, tous
 * enregistrés ensemble dans le chunk.
 */
public abstract class WarehouseBlockEntity extends OwnedBlockEntity {

    private UUID storeId = UUID.randomUUID();
    private final StoreLog<ItemKey> log = new StoreLog<>();
    /** Objets qu'une coupure a mis en double, à effacer de ce qui arrivera ici. */
    private final Map<ItemKey, Long> owed = new LinkedHashMap<>();
    /** Objets qu'une reprise rend à ce bloc sans qu'il ait la place : gardés à part, ils rentrent dès qu'elle se libère. */
    private final Map<ItemKey, Long> kept = new LinkedHashMap<>();
    private BlockStatus status = BlockStatus.NO_DATA;
    private boolean faulty;
    private boolean registered;

    protected WarehouseBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public final UUID storeId() {
        return storeId;
    }

    public final StoreLog<ItemKey> log() {
        return log;
    }

    /** Bloc copié avec ses données (créatif, structure) : il devient un autre bloc. */
    public final void renewId() {
        storeId = UUID.randomUUID();
        log.clear();
        owed.clear();
        kept.clear();
        setChanged();
    }

    public final BlockStatus status() {
        return faulty ? BlockStatus.ERROR : status;
    }

    /** Ce bloc vient de planter, ou s'est remis. */
    public final void setFaulty(boolean on) {
        if (on != faulty) {
            faulty = on;
            sync();
        }
    }

    public final void setStatus(BlockStatus s) {
        if (s != status) {
            status = s;
            sync();
        }
    }

    /** Relié aux données par ses voisins ? Le Terminal distant ne l'est jamais : il ne connaît que sa puce. */
    public boolean wired() {
        return true;
    }

    /** Un robot doit-il pouvoir venir devant ? */
    public boolean needsRail() {
        return true;
    }

    /** Ce qu'un robot peut y prendre maintenant. */
    public abstract long takeable(ItemKey key);

    /** Ce qu'un robot peut y poser maintenant. */
    public abstract long room(ItemKey key, long wanted);

    /** Applique un mouvement décidé par le serveur ; rend la quantité qui n'a pas pu l'être. */
    public abstract long move(ItemKey key, long delta);

    /** Défait un mouvement après une coupure, au-delà de la capacité s'il le faut ; rend ce qui n'a pas de place. */
    public abstract long undo(ItemKey key, long delta);

    /**
     * Le chunk et le registre des robots ne s'écrivent pas ensemble. Après une coupure, un joueur ou un coffre collé peut avoir
     * déjà les objets que les racks ont repris, ou les avoir gardés alors qu'un robot les porte : ils existent en double. Un
     * robot rapportera ici autant d'objets des racks, et ils s'effaceront en arrivant.
     */
    public void owe(ItemKey key, long n) {
        if (n > 0) {
            owed.merge(key, n, Long::sum);
            setChanged();
        }
    }

    public final long owed(ItemKey key) {
        return owed.getOrDefault(key, 0L);
    }

    public final Map<ItemKey, Long> debts() {
        return Map.copyOf(owed);
    }

    /** Efface jusqu'à {@code n} objets dus ; rend ce qui a été effacé. */
    protected final long settle(ItemKey key, long n) {
        long paid = Math.max(0, Math.min(n, owed(key)));
        if (paid > 0) {
            owed.compute(key, (k, had) -> had == paid ? null : had - paid);
            setChanged();
        }
        return paid;
    }

    /** Après une coupure, ce qui n'a pas de place ici : au sol, il disparaîtrait avant qu'un joueur ne le voie. */
    public void keep(ItemKey key, long n) {
        if (n > 0) {
            kept.merge(key, n, Long::sum);
            setChanged();
        }
    }

    public final Map<ItemKey, Long> kept() {
        return Map.copyOf(kept);
    }

    /** Fait rentrer ce qui est gardé à part, autant que la place le permet. */
    public final void stow() {
        kept().forEach((k, n) -> {
            long left = stash(k, n - settle(k, n));
            if (left < n) {
                kept.compute(k, (x, had) -> left == 0 ? null : left);
                setChanged();
            }
        });
    }

    /** Range ce qui était gardé à part ; rend ce qui n'a toujours pas de place. */
    protected long stash(ItemKey key, long n) {
        return undo(key, -n);
    }

    /** Ce qui attend d'être rangé dans un rack. */
    public Map<ItemKey, Long> deposited() {
        return Map.of();
    }

    /** Un Porteur peut-il venir maintenant, ou le dépôt est-il encore en cours ? */
    public boolean settled(long now) {
        return true;
    }

    public final long apply(Op<ItemKey> op) {
        // défaire ce mouvement plus tard reste juste : ce que le bloc n'aura pas redeviendra une dette
        long left = move(op.key(), op.delta() - settle(op.key(), op.delta()));
        log.add(op);
        setChanged();
        return left;
    }

    public final long revert(Op<ItemKey> op) {
        long left = undo(op.key(), op.delta());
        log.remove(op.id());
        setChanged();
        return left;
    }

    /** Envoie l'état affiché aux joueurs qui voient le bloc. */
    public final void sync() {
        if (level instanceof ServerLevel sl) {
            sl.getChunkSource().blockChanged(worldPosition);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel sl && !registered) {
            registered = true;
            WarehouseService.get(sl.getServer()).loaded(this);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level instanceof ServerLevel sl && registered) {
            registered = false;
            WarehouseService.get(sl.getServer()).unloaded(this);
        }
    }

    /** Le bloc disparaît du monde (cassé, remplacé). */
    public final void destroyed() {
        if (level instanceof ServerLevel sl && registered) {
            registered = false;
            WarehouseService.get(sl.getServer()).destroyed(this);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putUUID("StoreId", storeId);
        ListTag l = new ListTag();
        for (Op<ItemKey> op : log.all()) {
            l.add(saveOp(op));
        }
        tag.put("Log", l);
        ListTag debts = new ListTag();
        owed.forEach((k, n) -> debts.add(k.save(n)));
        tag.put("Owed", debts);
        ListTag extra = new ListTag();
        kept.forEach((k, n) -> extra.add(k.save(n)));
        tag.put("Kept", extra);
        saveContent(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.hasUUID("StoreId")) {
            storeId = tag.getUUID("StoreId");
        }
        if (tag.contains("Log")) {
            log.clear();
            for (Tag t : tag.getList("Log", Tag.TAG_COMPOUND)) {
                Op<ItemKey> op = loadOp((CompoundTag) t, storeId);
                if (op != null) {
                    log.add(op);
                }
            }
        }
        loadCounts(tag, "Owed", owed);
        loadCounts(tag, "Kept", kept);
        if (tag.contains("Status")) {
            status = BlockStatus.values()[Math.floorMod(tag.getByte("Status"), BlockStatus.values().length)];
        }
        loadContent(tag);
    }

    private static void loadCounts(CompoundTag tag, String name, Map<ItemKey, Long> into) {
        if (tag.contains(name)) {
            into.clear();
            for (Tag t : tag.getList(name, Tag.TAG_COMPOUND)) {
                ItemKey k = ItemKey.load((CompoundTag) t);
                if (k != null) {
                    into.put(k, ((CompoundTag) t).getLong("Count"));
                }
            }
        }
    }

    /** Contenu seul : aussi ce qu'emporte l'objet. */
    protected abstract void saveContent(CompoundTag tag);

    protected abstract void loadContent(CompoundTag tag);

    /** Ce que le client a besoin de voir : par défaut tout le contenu. */
    protected void saveClient(CompoundTag tag) {
        saveContent(tag);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = super.getUpdateTag();
        t.putByte("Status", (byte) status().ordinal());
        saveClient(t);
        return t;
    }

    public static CompoundTag saveOp(Op<ItemKey> op) {
        CompoundTag t = op.key().save(op.delta());
        t.putLong("S", op.id().session());
        t.putLong("Q", op.id().seq());
        return t;
    }

    @javax.annotation.Nullable
    public static Op<ItemKey> loadOp(CompoundTag t, UUID store) {
        ItemKey k = ItemKey.load(t);
        return k == null ? null : new Op<>(new OpId(t.getLong("S"), t.getLong("Q")), store, k, t.getLong("Count"));
    }
}
