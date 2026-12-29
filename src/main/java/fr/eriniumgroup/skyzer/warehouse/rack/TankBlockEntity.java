package fr.eriniumgroup.skyzer.warehouse.rack;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.NotNull;

import java.util.function.UnaryOperator;

/** Cuve : quatre fluides, un par case. Elle se remplit et se vide au seau, à la main, ou par un Porteur. */
public final class TankBlockEntity extends ShelfBlockEntity {

    private final RackStorage<ItemKey> storage;

    public TankBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.TANK_BE.get(), pos, state);
        storage = new RackStorage<>(tier(state).stacks(), k -> DropItem.is(k) ? DropItem.PILE : 0);
    }

    /** Millièmes de seau par case. */
    public static long capacity(RackTier tier) {
        return (long) tier.stacks() * DropItem.PILE;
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
        return RackBlockEntity.used(storage);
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

    /** Hauteur du fluide derrière un hublot, en huitièmes. */
    public int level(int slot) {
        return (int) Math.max(1, Math.min(8, 8 * storage.count(slot) / capacity(tier(getBlockState()))));
    }

    /** Un fluide ne se prend pas à main nue. */
    @Override
    public ItemKey handKey(int slot) {
        return null;
    }

    @Override
    public long tryHand(Shelf<ItemKey> into, int slot, ItemKey key, long n) {
        return ((RackStorage<ItemKey>) into).insert(slot, key, n);
    }

    @Override
    public String toggle(int slot) {
        if (!storage.toggleLock(slot)) {
            return null;
        }
        redraw();
        return storage.locked(slot) ? "warehouse.tank.locked" : "warehouse.rack.unlocked";
    }

    @Override
    protected void saveShelf(CompoundTag tag, UnaryOperator<ItemKey> look) {
        tag.put("Slots", RackBlockEntity.save(storage, look));
    }

    @Override
    protected void loadShelf(CompoundTag tag) {
        RackBlockEntity.load(storage, tag);
    }

    /** Une case, vue par un seau tenu en main : ce qui est promis à un robot n'est ni pris ni gêné. */
    IFluidHandler hand(int slot, boolean deposit, boolean take) {
        return new IFluidHandler() {
            private WarehouseService service() {
                return WarehouseService.get(((ServerLevel) level).getServer());
            }

            @Override
            public int getTanks() {
                return 1;
            }

            @Override
            public @NotNull FluidStack getFluidInTank(int tank) {
                return storage.key(slot) == null ? FluidStack.EMPTY : DropItem.fluid(storage.key(slot), storage.count(slot));
            }

            @Override
            public int getTankCapacity(int tank) {
                return (int) Math.min(Integer.MAX_VALUE, capacity(tier(getBlockState())));
            }

            @Override
            public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
                return true;
            }

            @Override
            public int fill(FluidStack from, FluidAction action) {
                if (from.isEmpty() || !deposit) {
                    return 0;
                }
                ItemKey k = DropItem.key(from);
                return (int) (action.simulate() ? service().handRoom(TankBlockEntity.this, slot, k, from.getAmount()) : service().handInsert(TankBlockEntity.this, slot, k, from.getAmount()));
            }

            @Override
            public @NotNull FluidStack drain(FluidStack what, FluidAction action) {
                return !what.isEmpty() && storage.key(slot) != null && DropItem.key(what).equals(storage.key(slot)) ? drain(what.getAmount(), action) : FluidStack.EMPTY;
            }

            @Override
            public @NotNull FluidStack drain(int max, FluidAction action) {
                ItemKey k = storage.key(slot);
                long n = k == null || !take ? 0 : Math.min(Math.min(max, storage.count(slot)), service().handFree(TankBlockEntity.this, k));
                if (n <= 0) {
                    return FluidStack.EMPTY;
                }
                if (action.execute()) {
                    change(() -> storage.extract(slot, n));
                }
                return DropItem.fluid(k, n);
            }
        };
    }
}
