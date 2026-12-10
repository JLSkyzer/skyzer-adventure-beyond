package fr.eriniumgroup.skyzer.fusion.port;

import fr.eriniumgroup.skyzer.fusion.FusionContent;
import fr.eriniumgroup.skyzer.fusion.FusionCoreBlockEntity;
import fr.eriniumgroup.skyzer.fusion.FusionInventory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * Port d'objets : fait entrer dans les entrées du noyau et sortir de ses sorties. Les Cœurs restent hors de portée
 * des tuyaux.
 */
public final class ItemPortBlockEntity extends FusionPortBlockEntity {

    private final IItemHandler handler = new IItemHandler() {
        @Override
        public int getSlots() {
            return FusionInventory.INPUTS + FusionInventory.OUTPUTS;
        }

        private int real(int slot) {
            return slot < FusionInventory.INPUTS ? slot : FusionInventory.FIRST_OUTPUT + slot - FusionInventory.INPUTS;
        }

        @Nonnull
        @Override
        public ItemStack getStackInSlot(int slot) {
            FusionCoreBlockEntity core = core();
            return core == null ? ItemStack.EMPTY : core.inventory().getStackInSlot(real(slot));
        }

        @Nonnull
        @Override
        public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
            FusionCoreBlockEntity core = core();
            return core == null || slot >= FusionInventory.INPUTS ? stack
                    : core.inventory().insertItem(slot, stack, simulate);
        }

        @Nonnull
        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            FusionCoreBlockEntity core = core();
            return core == null || slot < FusionInventory.INPUTS ? ItemStack.EMPTY
                    : core.inventory().extractItem(real(slot), amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return slot < FusionInventory.INPUTS;
        }
    };

    private LazyOptional<IItemHandler> holder = LazyOptional.of(() -> handler);

    public ItemPortBlockEntity(BlockPos pos, BlockState state) {
        super(FusionContent.ITEM_PORT_ENTITY.get(), pos, state);
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            return holder.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        holder.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        holder = LazyOptional.of(() -> handler);
    }
}
