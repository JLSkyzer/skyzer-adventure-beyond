package fr.eriniumgroup.skyzer.warehouse.rack;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.UnaryOperator;

/** Rack : quatre cases, un objet par case. */
public final class RackBlockEntity extends ShelfBlockEntity {

    private final RackStorage<ItemKey> storage;

    public RackBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.RACK_BE.get(), pos, state);
        storage = new RackStorage<>(tier(state).stacks(), k -> DropItem.is(k) ? 0 : k.maxStack());
    }

    /** Lecture seule hors de ce paquet. */
    public RackStorage<ItemKey> storage() {
        return storage;
    }

    @Override
    public Shelf<ItemKey> shelf() {
        return storage;
    }

    @Override
    protected void resize(RackTier tier) {
        storage.setStacksPerSlot(tier.stacks());
    }

    @Override
    public int cases() {
        return RackStorage.SLOTS;
    }

    @Override
    public int usedCases() {
        return used(storage);
    }

    static int used(RackStorage<ItemKey> storage) {
        int n = 0;
        for (int i = 0; i < RackStorage.SLOTS; i++) {
            n += storage.key(i) != null ? 1 : 0;
        }
        return n;
    }

    @Override
    public ItemKey shownKey(int slot) {
        return storage.key(slot);
    }

    @Override
    public long shownCount(int slot) {
        return storage.count(slot);
    }

    @Override
    public boolean shownLocked(int slot) {
        return storage.locked(slot);
    }

    @Override
    public long tryHand(Shelf<ItemKey> into, int slot, ItemKey key, long n) {
        return ((RackStorage<ItemKey>) into).insert(slot, key, n);
    }

    @Override
    protected long takeHand(int slot, ItemKey key, long n) {
        return storage.extract(slot, n);
    }

    @Override
    public String toggle(int slot) {
        if (!storage.toggleLock(slot)) {
            return null;
        }
        redraw();
        return storage.locked(slot) ? "warehouse.rack.locked" : "warehouse.rack.unlocked";
    }

    @Override
    protected void saveShelf(CompoundTag tag, UnaryOperator<ItemKey> look) {
        tag.put("Slots", save(storage, look));
    }

    static ListTag save(RackStorage<ItemKey> storage, UnaryOperator<ItemKey> look) {
        ListTag l = new ListTag();
        for (int i = 0; i < RackStorage.SLOTS; i++) {
            if (storage.key(i) != null) {
                CompoundTag t = look.apply(storage.key(i)).save(storage.count(i));
                t.putByte("Slot", (byte) i);
                if (storage.locked(i)) {
                    t.putBoolean("Locked", true);
                }
                l.add(t);
            }
        }
        return l;
    }

    @Override
    protected void loadShelf(CompoundTag tag) {
        load(storage, tag);
    }

    static void load(RackStorage<ItemKey> storage, CompoundTag tag) {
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
                storage.set(Math.floorMod(c.getByte("Slot"), RackStorage.SLOTS), k, c.getLong("Count"), c.getBoolean("Locked"));
            }
        }
    }
}
