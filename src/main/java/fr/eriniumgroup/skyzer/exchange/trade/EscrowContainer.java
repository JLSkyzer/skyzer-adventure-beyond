package fr.eriniumgroup.skyzer.exchange.trade;

import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** Vue conteneur de la garde d'un joueur : lit et écrit directement la liste de la {@link TradeEscrowData}. */
public final class EscrowContainer implements Container {

    private final TradeEscrowData data;
    private final NonNullList<ItemStack> items;
    private final Runnable changed;

    public EscrowContainer(TradeEscrowData data, UUID session, UUID owner, Runnable changed) {
        this.data = data;
        this.items = data.items(session, owner);
        this.changed = changed;
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack out = ContainerHelper.removeItem(items, slot, amount);
        setChanged();
        return out;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack out = ContainerHelper.takeItem(items, slot);
        setChanged();
        return out;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        setChanged();
    }

    @Override
    public void setChanged() {
        data.setDirty();
        changed.run();
    }

    @Override
    public boolean stillValid(Player p) {
        return true;
    }

    @Override
    public void clearContent() {
        items.clear();
        setChanged();
    }
}
