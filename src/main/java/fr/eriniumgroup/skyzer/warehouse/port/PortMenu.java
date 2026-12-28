package fr.eriniumgroup.skyzer.warehouse.port;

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
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Menu d'un Importeur ou d'un Exporteur : neuf images d'objets choisis, puis les neuf cases du tampon. Un clic sur une image
 * la change ; aucun objet n'en sort et aucun n'y entre.
 */
public final class PortMenu extends AbstractContainerMenu implements HybridMenu {

    public static final String SCREEN = "warehouse_port";
    private static final int N = PortBlockEntity.SLOTS;
    private static final int FILTER_Y = 29, BUFFER_Y = 105, INV_Y = 137;
    public static final int PANEL_WIDTH = 176, PANEL_HEIGHT = INV_Y + 81, SIDE_WIDTH = 214;

    private final BlockPos pos;
    private final IItemHandlerModifiable filter;

    public PortMenu(int id, Inventory inv, BlockPos pos, @Nullable PortBlockEntity be) {
        super(WarehouseContent.PORT_MENU.get(), id);
        this.pos = pos;
        this.filter = be == null ? new ItemStackHandler(N) : be.filter();
        IItemHandlerModifiable buffer = be == null ? new ItemStackHandler(N) : be.buffer();
        for (int i = 0; i < N; i++) {
            addSlot(new SlotItemHandler(filter, i, 8 + i * 18, FILTER_Y) {
                @Override
                public boolean mayPlace(ItemStack s) {
                    return false;
                }

                @Override
                public boolean mayPickup(Player p) {
                    return false;
                }
            });
        }
        for (int i = 0; i < N; i++) {
            addSlot(new SlotItemHandler(buffer, i, 8 + i * 18, BUFFER_Y) {
                @Override
                public boolean mayPlace(ItemStack s) {
                    return false;
                }

                @Override
                public void setChanged() {
                    buffer.setStackInSlot(getSlotIndex(), getItem());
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

    /** Clic sur une image : elle prend l'objet tenu, ou se vide. La pile tenue ne change jamais. */
    @Override
    public void clicked(int slot, int button, ClickType type, Player p) {
        if (slot < 0 || slot >= N) {
            super.clicked(slot, button, type, p);
        } else if (type == ClickType.PICKUP || type == ClickType.QUICK_MOVE) {
            filter.setStackInSlot(slot, type == ClickType.QUICK_MOVE || known(getCarried()) ? ItemStack.EMPTY : getCarried().copyWithCount(getCarried().isEmpty() ? 0 : 1));
        }
    }

    private boolean known(ItemStack s) {
        for (int i = 0; i < N; i++) {
            if (!s.isEmpty() && ItemStack.isSameItemSameTags(filter.getStackInSlot(i), s)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack s, Slot slot) {
        return slot.index >= N && super.canTakeItemForPickAll(s, slot);
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return slot.index >= 2 * N;
    }

    /** Du tampon vers les poches ; depuis les poches, l'objet est ajouté au choix et reste où il est. */
    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (index < N || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack s = slot.getItem();
        if (index >= 2 * N) {
            for (int i = 0; i < N && !known(s); i++) {
                if (filter.getStackInSlot(i).isEmpty()) {
                    filter.setStackInSlot(i, s.copyWithCount(1));
                }
            }
            return ItemStack.EMPTY;
        }
        ItemStack before = s.copy();
        if (!moveItemStackTo(s, 2 * N, slots.size(), true)) {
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
        return List.of(new WebSlotZone("filter", 7, FILTER_Y - 1, 9, 1), new WebSlotZone("buffer", 7, BUFFER_Y - 1, 9, 1),
                new WebSlotZone("inventory", 7, INV_Y - 1, 9, 3), new WebSlotZone("hotbar", 7, INV_Y + 57, 9, 1));
    }

    @Override
    public boolean stillValid(Player p) {
        return !(p instanceof ServerPlayer sp) || Guard.realPlayer(sp) && Guard.near(sp, p.level().dimension(), pos, 8.0)
                && p.level().getBlockEntity(pos) instanceof PortBlockEntity be && WarehouseAccess.may(sp, be, WarehouseRight.MANAGE);
    }
}
