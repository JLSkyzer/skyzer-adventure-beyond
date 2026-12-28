package fr.eriniumgroup.skyzer.messenger.terminal;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;

/** Cases que l'on voit sans pouvoir y toucher : les améliorations d'un terminal partagé restent à son propriétaire. */
record ShownItems(IItemHandler of) implements IItemHandler {

    @Override
    public int getSlots() {
        return of.getSlots();
    }

    @Override
    public @NotNull ItemStack getStackInSlot(int slot) {
        return of.getStackInSlot(slot);
    }

    @Override
    public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
        return stack;
    }

    @Override
    public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
        return ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        return of.getSlotLimit(slot);
    }

    @Override
    public boolean isItemValid(int slot, @NotNull ItemStack stack) {
        return false;
    }
}
