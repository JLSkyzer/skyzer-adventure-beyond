package fr.eriniumgroup.skyzer.essentials.util;

import fr.eriniumgroup.skyzer.essentials.EssentialsContent;
import fr.eriniumgroup.skyzer.web.HybridMenu;
import fr.eriniumgroup.skyzer.web.WebSlotZone;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Corbeille : 27 cases détruites à la fermeture (côté serveur), inventaire du joueur dessous. */
public final class TrashMenu extends AbstractContainerMenu implements HybridMenu {

    public static final int PANEL_WIDTH = 176;
    public static final int PANEL_HEIGHT = 222;

    private static final List<WebSlotZone> ZONES = List.of(
            new WebSlotZone("trash", 7, 17, 9, 3),
            new WebSlotZone("inventory", 7, 139, 9, 3),
            new WebSlotZone("hotbar", 7, 197, 9, 1));

    private final Container trash = new SimpleContainer(27);

    public TrashMenu(int id, Inventory inv) {
        super(EssentialsContent.TRASH_MENU.get(), id);
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(trash, c + r * 9, 8 + c * 18, 18 + r * 18));
            }
        }
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(inv, 9 + r * 9 + c, 8 + c * 18, 140 + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            addSlot(new Slot(inv, c, 8 + c * 18, 198));
        }
    }

    public Container trash() {
        return trash;
    }

    @Override
    public String webScreen() {
        return "trash";
    }

    @Override
    public int panelWidth() {
        return PANEL_WIDTH;
    }

    @Override
    public int panelHeight() {
        return PANEL_HEIGHT;
    }

    @Override
    public List<WebSlotZone> zones() {
        return ZONES;
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack s = slot.getItem(), ret = s.copy();
        boolean ok = index < 27 ? moveItemStackTo(s, 27, slots.size(), true) : moveItemStackTo(s, 0, 27, false);
        if (!ok) {
            return ItemStack.EMPTY;
        }
        if (s.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return ret;
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        trash.clearContent();
    }

    @Override
    public boolean stillValid(Player p) {
        return true;
    }
}
