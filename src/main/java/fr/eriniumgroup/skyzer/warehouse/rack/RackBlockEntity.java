package fr.eriniumgroup.skyzer.warehouse.rack;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Consumer;

/** Contenu d'un rack. Aucune capability d'objets : seuls un robot ou une main le remplissent et le vident. */
public final class RackBlockEntity extends WarehouseBlockEntity {

    /** Client seulement : prévenu quand un rack arrive, change ou disparaît. */
    private static Consumer<RackBlockEntity> view = be -> {};

    private final RackStorage<ItemKey> storage;

    public RackBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.RACK_BE.get(), pos, state);
        storage = new RackStorage<>(tier(state).stacks(), ItemKey::maxStack);
    }

    public static void setView(Consumer<RackBlockEntity> v) {
        view = v;
    }

    private void show() {
        if (level != null && level.isClientSide) {
            view.accept(this);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        show();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        show();
    }

    private static RackTier tier(BlockState state) {
        return state.getBlock() instanceof RackBlock b ? b.tier() : RackTier.BASE;
    }

    /** Lecture seule hors de ce paquet : toute modification passe par {@link #change}. */
    public RackStorage<ItemKey> storage() {
        return storage;
    }

    void refreshTier() {
        storage.setStacksPerSlot(tier(getBlockState()).stacks());
        setChanged();
        sync();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        storage.setStacksPerSlot(tier(state).stacks());
        show();
    }

    private long changed(ItemKey key, long delta) {
        if (delta != 0) {
            setChanged();
            sync();
            if (level instanceof ServerLevel sl) {
                WarehouseService.get(sl.getServer()).stockChanged(this, key, delta);
            }
        }
        return delta;
    }

    /** Main du joueur : une seule case. */
    public long handInsert(int slot, ItemKey key, long n) {
        return changed(key, storage.insert(slot, key, n));
    }

    public long handExtract(int slot, long n) {
        ItemKey key = storage.key(slot);
        return key == null ? 0 : -changed(key, -storage.extract(slot, n));
    }

    @Override
    public long takeable(ItemKey key) {
        return storage.count(key);
    }

    @Override
    public long room(ItemKey key, long wanted) {
        return storage.copy().insert(key, wanted);
    }

    @Override
    public long move(ItemKey key, long delta) {
        long done = delta > 0 ? changed(key, storage.insert(key, delta)) : changed(key, -storage.extract(key, -delta));
        return Math.abs(delta) - Math.abs(done);
    }

    @Override
    public long undo(ItemKey key, long delta) {
        if (delta > 0) {
            return delta + changed(key, -storage.extract(key, delta));
        }
        long left = storage.forceInsert(key, -delta);
        changed(key, -delta - left);
        return left;
    }

    /** L'objet qui emporte le contenu : sans données s'il est vide, pour s'empiler. */
    public ItemStack asItem(Block block) {
        ItemStack stack = new ItemStack(block);
        if (!storage.isEmpty()) {
            CompoundTag t = new CompoundTag();
            saveContent(t);
            stack.getOrCreateTag().put("BlockEntityTag", t);
        }
        return stack;
    }

    @Override
    protected void saveContent(CompoundTag tag) {
        tag.put("Slots", save(storage));
    }

    private static ListTag save(RackStorage<ItemKey> s) {
        ListTag l = new ListTag();
        for (int i = 0; i < RackStorage.SLOTS; i++) {
            if (s.key(i) != null) {
                CompoundTag t = s.key(i).save(s.count(i));
                t.putByte("Slot", (byte) i);
                l.add(t);
            }
        }
        return l;
    }

    @Override
    protected void loadContent(CompoundTag tag) {
        if (!tag.contains("Slots")) {
            return;
        }
        for (int i = 0; i < RackStorage.SLOTS; i++) {
            storage.set(i, null, 0);
        }
        for (Tag t : tag.getList("Slots", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            ItemKey k = ItemKey.load(c);
            if (k != null) {
                storage.set(Math.floorMod(c.getByte("Slot"), RackStorage.SLOTS), k, c.getLong("Count"));
            }
        }
        show();
    }
}
