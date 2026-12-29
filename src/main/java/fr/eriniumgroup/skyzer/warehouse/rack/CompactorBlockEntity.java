package fr.eriniumgroup.skyzer.warehouse.rack;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * Rack compacteur : une matière, vue à la fois en pépites, lingots et blocs. La plus grande forme occupe la case du haut. La
 * première main qui y dépose choisit la matière ; vide, Maj + clic droit la libère.
 */
public final class CompactorBlockEntity extends ShelfBlockEntity {

    private final CompactStorage<ItemKey> storage;

    public CompactorBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.COMPACTOR_BE.get(), pos, state);
        storage = new CompactStorage<>(stacks(tier(state)), ItemKey::maxStack,
                k -> level instanceof ServerLevel sl ? Compacting.chain(sl, k) : List.of());
    }

    /** Piles de la plus grande forme : autant qu'un rack plein du même palier. */
    public static int stacks(RackTier tier) {
        return tier.stacks() * RackStorage.SLOTS;
    }

    public CompactStorage<ItemKey> storage() {
        return storage;
    }

    @Override
    public Shelf<ItemKey> shelf() {
        return storage;
    }

    @Override
    protected void resize(RackTier tier) {
        storage.setStacks(stacks(tier));
    }

    @Override
    public int cases() {
        return 1;
    }

    @Override
    public int usedCases() {
        return storage.forms().isEmpty() ? 0 : 1;
    }

    /** Case 0 : la plus grande forme ; 2 puis 3 : les suivantes. */
    @Nullable
    private CompactStorage.Form<ItemKey> form(int slot) {
        int down = slot == 0 ? 0 : slot - 1, i = storage.forms().size() - 1 - down;
        return slot == 1 || i < 0 ? null : storage.forms().get(i);
    }

    @Override
    public ItemKey shownKey(int slot) {
        CompactStorage.Form<ItemKey> f = form(slot);
        return f == null ? null : f.key();
    }

    @Override
    public long shownCount(int slot) {
        CompactStorage.Form<ItemKey> f = form(slot);
        return f == null ? 0 : storage.units() / f.units();
    }

    @Override
    public boolean wide(int slot) {
        return slot < 2;
    }

    @Override
    public long tryHand(Shelf<ItemKey> into, int slot, ItemKey key, long n) {
        ((CompactStorage<ItemKey>) into).choose(key);
        return into.insert(key, n);
    }

    @Override
    public String toggle(int slot) {
        if (!storage.release()) {
            return null;
        }
        redraw();
        return "warehouse.compactor.free";
    }

    @Override
    protected void saveShelf(CompoundTag tag, UnaryOperator<ItemKey> look) {
        ListTag l = new ListTag();
        storage.forms().forEach(f -> l.add(look.apply(f.key()).save(f.units())));
        tag.put("Forms", l);
        tag.putLong("Units", storage.units());
    }

    @Override
    protected void loadShelf(CompoundTag tag) {
        if (!tag.contains("Forms")) {
            return;
        }
        List<CompactStorage.Form<ItemKey>> forms = new ArrayList<>();
        for (Tag t : tag.getList("Forms", Tag.TAG_COMPOUND)) {
            ItemKey k = ItemKey.load((CompoundTag) t);
            if (k != null) {
                forms.add(new CompactStorage.Form<>(k, Math.max(1, ((CompoundTag) t).getLong("Count"))));
            }
        }
        storage.set(forms, tag.getLong("Units"));
    }
}
