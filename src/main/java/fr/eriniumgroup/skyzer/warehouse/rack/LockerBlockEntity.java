package fr.eriniumgroup.skyzer.warehouse.rack;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.UnaryOperator;

/** Casier : 27 objets qui ne s'empilent pas, et 27 de plus à chaque palier. Fermé, il ne montre pas son contenu. */
public final class LockerBlockEntity extends ShelfBlockEntity {

    private static final int CASES = 27;

    private final LockerStorage<ItemKey> storage;
    /** Client seulement : combien d'objets, sans leurs données. */
    private int seen;

    public LockerBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.LOCKER_BE.get(), pos, state);
        storage = new LockerStorage<>(cases(tier(state)), ItemKey::maxStack);
    }

    public static int cases(RackTier tier) {
        return CASES * (tier.ordinal() + 1);
    }

    @Override
    public Shelf<ItemKey> shelf() {
        return storage;
    }

    @Override
    protected void resize(RackTier tier) {
        storage.setCases(cases(tier));
    }

    @Override
    public int cases() {
        return storage.cases();
    }

    @Override
    public int usedCases() {
        return level != null && level.isClientSide ? seen : (int) storage.used();
    }

    @Override
    public ItemKey handKey(int slot) {
        return storage.last();
    }

    @Override
    public boolean canTake(int slot) {
        return usedCases() > 0;
    }

    @Override
    protected void saveClient(CompoundTag tag) {
        tag.putInt("Seen", (int) storage.used());
    }

    @Override
    protected void saveShelf(CompoundTag tag, UnaryOperator<ItemKey> look) {
        ListTag l = new ListTag();
        storage.each((k, n) -> l.add(look.apply(k).save(n)));
        tag.put("Items", l);
    }

    @Override
    protected void loadShelf(CompoundTag tag) {
        seen = tag.getInt("Seen");
        if (!tag.contains("Items")) {
            return;
        }
        storage.clear();
        for (Tag t : tag.getList("Items", Tag.TAG_COMPOUND)) {
            ItemKey k = ItemKey.load((CompoundTag) t);
            if (k != null) {
                // au-delà de la capacité s'il le faut : le palier n'est pas toujours connu avant le contenu
                storage.forceInsert(k, ((CompoundTag) t).getLong("Count"));
            }
        }
    }
}
