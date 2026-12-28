package fr.eriniumgroup.skyzer.warehouse.craft;

import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.web.HybridMenu;
import fr.eriniumgroup.skyzer.web.WebSlotZone;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Menu du Terminal de dépôt : on y prend, on n'y met rien. */
public final class OutputMenu extends AbstractContainerMenu implements HybridMenu {

    public static final String SCREEN = "warehouse_output";
    private static final int N = OutputBlockEntity.SLOTS, BIN_Y = 29, INV_Y = 95;
    public static final int PANEL_WIDTH = 176, PANEL_HEIGHT = INV_Y + 81, SIDE_WIDTH = 190;

    private final BlockPos pos;

    public OutputMenu(int id, Inventory inv, BlockPos pos, @Nullable OutputBlockEntity be) {
        super(WarehouseContent.OUTPUT_MENU.get(), id);
        this.pos = pos;
        IItemHandlerModifiable bin = be == null ? new ItemStackHandler(N) : be.bin();
        for (int i = 0; i < N; i++) {
            addSlot(new SlotItemHandler(bin, i, 8 + i % 9 * 18, BIN_Y + i / 9 * 18) {
                @Override
                public boolean mayPlace(ItemStack s) {
                    return false;
                }

                @Override
                public boolean mayPickup(Player p) {
                    return super.mayPickup(p) && (be == null || !(p instanceof ServerPlayer sp) || WarehouseAccess.may(sp, be, WarehouseRight.TAKE));
                }

                /** Un maj + clic modifie la pile en place : sans ce rappel le bloc ne serait pas marqué modifié. */
                @Override
                public void setChanged() {
                    bin.setStackInSlot(getSlotIndex(), getItem());
                }
            });
        }
        for (int i = 0; i < 27; i++) {
            addSlot(new Slot(inv, 9 + i, 8 + i % 9 * 18, INV_Y + i / 9 * 18));
        }
        for (int i = 0; i < 9; i++) {
            addSlot(new Slot(inv, i, 8 + i * 18, INV_Y + 58));
        }
    }

    public BlockPos pos() {
        return pos;
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (index >= N || !slot.hasItem() || !slot.mayPickup(p)) {
            return ItemStack.EMPTY;
        }
        ItemStack s = slot.getItem(), before = s.copy();
        if (!moveItemStackTo(s, N, slots.size(), true)) {
            return ItemStack.EMPTY;
        }
        if (s.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }

    @Override
    public String webScreen() {
        return SCREEN;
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
    public int sideWidth() {
        return SIDE_WIDTH;
    }

    @Override
    public boolean sideAligned() {
        return true;
    }

    @Override
    public List<WebSlotZone> zones() {
        return List.of(new WebSlotZone("output", 7, BIN_Y - 1, 9, 3), new WebSlotZone("inventory", 7, INV_Y - 1, 9, 3), new WebSlotZone("hotbar", 7, INV_Y + 57, 9, 1));
    }

    @Override
    public boolean stillValid(Player p) {
        return !(p instanceof ServerPlayer sp) || Guard.realPlayer(sp) && Guard.near(sp, p.level().dimension(), pos, 8.0)
                && p.level().getBlockEntity(pos) instanceof OutputBlockEntity be && WarehouseAccess.may(sp, be, WarehouseRight.SEE);
    }
}
