package fr.eriniumgroup.skyzer.warehouse.rack;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.state.BlockState;

/** Rack : quatre cases, un objet par case. */
public final class RackBlockEntity extends ShelfBlockEntity {

    private final RackStorage<ItemKey> storage;

    public RackBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.RACK_BE.get(), pos, state);
        storage = new RackStorage<>(tier(state).stacks(), ItemKey::maxStack);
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
    protected void saveShelf(CompoundTag tag) {
        ListTag l = new ListTag();
        for (int i = 0; i < RackStorage.SLOTS; i++) {
            if (storage.key(i) != null) {
                CompoundTag t = storage.key(i).save(storage.count(i));
                t.putByte("Slot", (byte) i);
                if (storage.locked(i)) {
                    t.putBoolean("Locked", true);
                }
                l.add(t);
            }
        }
        tag.put("Slots", l);
    }

    @Override
    protected void loadShelf(CompoundTag tag) {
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
