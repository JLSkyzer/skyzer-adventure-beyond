package fr.eriniumgroup.skyzer.messenger.auto;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;

/** Vue d'un tampon pour les câbles : insertion seulement, ou extraction seulement. */
record OneWayItems(IItemHandler inner, boolean insertOnly) implements IItemHandler {

    @Override
    public int getSlots() {
        return inner.getSlots();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return inner.getStackInSlot(slot);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return insertOnly ? inner.insertItem(slot, stack, simulate) : stack;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return insertOnly ? ItemStack.EMPTY : inner.extractItem(slot, amount, simulate);
    }

    @Override
    public int getSlotLimit(int slot) {
        return inner.getSlotLimit(slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return insertOnly && inner.isItemValid(slot, stack);
    }
}
