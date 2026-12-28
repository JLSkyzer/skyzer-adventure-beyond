package fr.eriniumgroup.skyzer.warehouse.remote;

import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfItem;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseLinks;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.web.HybridMenu;
import fr.eriniumgroup.skyzer.web.WebSlotZone;
import java.util.List;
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

/** Menu du Terminal distant : la puce, ce qui arrive (18), ce qui part (18), l'inventaire. */
public final class RemoteMenu extends AbstractContainerMenu implements HybridMenu {

    public static final String SCREEN = "warehouse_remote";
    private static final int N = RemoteBlockEntity.SLOTS, OUT = 1, IN = OUT + N, INV = IN + N;
    private static final int CHIP_X = 152, CHIP_Y = 7, OUT_Y = 36, IN_Y = 84, INV_Y = 132;
    public static final int PANEL_WIDTH = 176, PANEL_HEIGHT = INV_Y + 81, SIDE_WIDTH = 250;

    private final BlockPos pos;

    /** Un maj-clic modifie la pile en place : sans ce rappel le bloc ne serait pas marqué modifié. */
    private static class BinSlot extends SlotItemHandler {
        BinSlot(IItemHandlerModifiable h, int i, int x, int y) {
            super(h, i, x, y);
        }

        @Override
        public void setChanged() {
            ((IItemHandlerModifiable) getItemHandler()).setStackInSlot(getSlotIndex(), getItem());
        }
    }

    public RemoteMenu(int id, Inventory inv, BlockPos pos, @Nullable RemoteBlockEntity be) {
        super(WarehouseContent.REMOTE_MENU.get(), id);
        this.pos = pos;
        addSlot(new BinSlot(be == null ? new ItemStackHandler(1) : be.chip(), 0, CHIP_X, CHIP_Y) {
            @Override
            public boolean mayPlace(ItemStack s) {
                return s.getItem() instanceof ChipItem && may(inv.player, be, WarehouseRight.TAKE) && allowed(inv.player, s, WarehouseRight.SEE);
            }

            @Override
            public boolean mayPickup(Player p) {
                return may(p, be, WarehouseRight.TAKE);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        IItemHandlerModifiable out = be == null ? new ItemStackHandler(N) : be.out(), in = be == null ? new ItemStackHandler(N) : be.in();
        for (int i = 0; i < N; i++) {
            addSlot(new BinSlot(out, i, 8 + i % 9 * 18, OUT_Y + i / 9 * 18) {
                @Override
                public boolean mayPlace(ItemStack s) {
                    return false;
                }

                @Override
                public boolean mayPickup(Player p) {
                    return may(p, be, WarehouseRight.TAKE);
                }
            });
        }
        for (int i = 0; i < N; i++) {
            addSlot(new BinSlot(in, i, 8 + i % 9 * 18, IN_Y + i / 9 * 18) {
                @Override
                public boolean mayPlace(ItemStack s) {
                    return !ShelfItem.hasContent(s) && super.mayPlace(s) && may(inv.player, be, WarehouseRight.DEPOSIT) && (be == null || allowed(inv.player, be.chip().getStackInSlot(0), WarehouseRight.DEPOSIT));
                }

                @Override
                public boolean mayPickup(Player p) {
                    return may(p, be, WarehouseRight.TAKE);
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

    private static boolean may(Player p, @Nullable RemoteBlockEntity be, WarehouseRight right) {
        return be == null || !(p instanceof ServerPlayer sp) || WarehouseAccess.may(sp, be, right);
    }

    /** La puce d'un Entrepôt où ce joueur n'a aucun droit ne sert pas à remplir ses racks. */
    private static boolean allowed(Player p, ItemStack chip, WarehouseRight right) {
        if (!(p instanceof ServerPlayer sp)) {
            return true;
        }
        WarehouseLinks links = WarehouseService.get(sp.server).links();
        Link l = links.of(chip);
        return l == null || links.may(sp, l, right);
    }

    public BlockPos pos() {
        return pos;
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(p)) {
            return ItemStack.EMPTY;
        }
        ItemStack s = slot.getItem(), before = s.copy();
        boolean chip = s.getItem() instanceof ChipItem && !slots.get(0).hasItem();
        if (!(index < INV ? moveItemStackTo(s, INV, slots.size(), true) : chip ? moveItemStackTo(s, 0, 1, false) : moveItemStackTo(s, IN, INV, false))) {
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
        return List.of(new WebSlotZone("chip", CHIP_X - 1, CHIP_Y - 1, 1, 1), new WebSlotZone("output", 7, OUT_Y - 1, 9, 2), new WebSlotZone("input", 7, IN_Y - 1, 9, 2),
                new WebSlotZone("inventory", 7, INV_Y - 1, 9, 3), new WebSlotZone("hotbar", 7, INV_Y + 57, 9, 1));
    }

    @Override
    public boolean stillValid(Player p) {
        return !(p instanceof ServerPlayer sp) || Guard.realPlayer(sp) && Guard.near(sp, p.level().dimension(), pos, 8.0)
                && p.level().getBlockEntity(pos) instanceof RemoteBlockEntity be && WarehouseAccess.may(sp, be, WarehouseRight.SEE);
    }
}
