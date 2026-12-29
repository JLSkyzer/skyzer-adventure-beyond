package fr.eriniumgroup.skyzer.warehouse.craft;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import fr.eriniumgroup.skyzer.warehouse.net.PromisedBin;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.function.Consumer;

/** Terminal de dépôt (S7.3) : les robots y posent ce qui vient d'être fabriqué, le joueur le prend. Rien d'autre n'y entre. */
public final class OutputBlockEntity extends WarehouseBlockEntity {

    public static final int SLOTS = 27;

    private final PromisedBin bin = new PromisedBin(SLOTS, this::setChanged, () -> level == null ? 0 : level.getGameTime());

    public OutputBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.OUTPUT_BE.get(), pos, state);
    }

    public PromisedBin bin() {
        return bin;
    }

    public long room(ItemKey key, long wanted, Map<ItemKey, Long> coming) {
        return Bins.room(bin, key, wanted, coming);
    }

    @Override
    public long takeable(ItemKey key) {
        return 0;
    }

    @Override
    public long room(ItemKey key, long wanted) {
        return room(key, wanted, Map.of());
    }

    @Override
    public long move(ItemKey key, long delta) {
        return delta > 0 ? bin.put(key, delta) : -delta - Bins.take(bin, key, -delta);
    }

    @Override
    public long undo(ItemKey key, long delta) {
        return delta > 0 ? delta - Bins.take(bin, key, delta) : Bins.put(bin, key, -delta);
    }

    /** Combien de ces objets sont là, au plus {@code most}. */
    public long has(ItemKey key, long most) {
        return Math.min(most, Bins.content(bin).getOrDefault(key, 0L));
    }

    public void dropAll(Consumer<ItemStack> to) {
        for (int i = 0; i < SLOTS; i++) {
            if (!bin.getStackInSlot(i).isEmpty()) {
                to.accept(bin.getStackInSlot(i));
                bin.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    @Override
    protected void saveContent(CompoundTag tag) {
        tag.put("Bin", bin.serializeNBT());
        bin.savePromises(tag);
    }

    @Override
    protected void loadContent(CompoundTag tag) {
        if (tag.contains("Bin")) {
            bin.deserializeNBT(tag.getCompound("Bin"));
            bin.loadPromises(tag, 0);
        }
    }

    /** Le client voit le contenu dans le menu ouvert, pas ici. */
    @Override
    protected void saveClient(CompoundTag tag) {}
}
