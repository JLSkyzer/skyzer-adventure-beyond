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

import java.util.UUID;

/**
 * Bloc de l'Entrepôt servi par un robot : un identifiant, un contenu, et le journal des mouvements déjà appliqués, tous
 * enregistrés ensemble dans le chunk.
 */
public abstract class WarehouseBlockEntity extends OwnedBlockEntity {

    private UUID storeId = UUID.randomUUID();
    private final StoreLog<ItemKey> log = new StoreLog<>();
    private BlockStatus status = BlockStatus.NO_DATA;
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
        setChanged();
    }

    public final BlockStatus status() {
        return status;
    }

    public final void setStatus(BlockStatus s) {
        if (s != status) {
            status = s;
            sync();
        }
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

    public final long apply(Op<ItemKey> op) {
        long left = move(op.key(), op.delta());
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
        if (tag.contains("Status")) {
            status = BlockStatus.values()[Math.floorMod(tag.getByte("Status"), BlockStatus.values().length)];
        }
        loadContent(tag);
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
        t.putByte("Status", (byte) status.ordinal());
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
