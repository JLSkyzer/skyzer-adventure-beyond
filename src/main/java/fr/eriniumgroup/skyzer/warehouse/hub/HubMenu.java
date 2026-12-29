package fr.eriniumgroup.skyzer.warehouse.hub;

import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfItem;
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
import java.util.function.Predicate;

/** Menu du Hub : dépôt (27), retrait (27), inventaire. La page montre le stock et la file à côté. */
public final class HubMenu extends AbstractContainerMenu implements HybridMenu {

    public static final String SCREEN = "warehouse_hub";
    private static final int BIN = HubBlockEntity.SLOTS, OUT_END = 2 * BIN;
    private static final int OUTPUT_Y = 29, INPUT_Y = 95, INV_Y = 157;

    private final BlockPos pos;

    /** Un maj-clic modifie la pile en place : sans ce rappel le bloc ne serait pas marqué modifié. */
    private static class BinSlot extends SlotItemHandler {
        BinSlot(IItemHandlerModifiable h, int i, int x, int y) {
            super(h, i, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack s) {
            return !ShelfItem.hasContent(s) && super.mayPlace(s);
        }

        @Override
        public void setChanged() {
            ((IItemHandlerModifiable) getItemHandler()).setStackInSlot(getSlotIndex(), getItem());
        }
    }

    public HubMenu(int id, Inventory inv, BlockPos pos, @Nullable HubBlockEntity be) {
        super(WarehouseContent.HUB_MENU.get(), id);
        this.pos = pos;
        IItemHandlerModifiable out = be == null ? new ItemStackHandler(BIN) : be.output();
        IItemHandlerModifiable in = be == null ? new ItemStackHandler(BIN) : be.input();
        for (int i = 0; i < BIN; i++) {
            addSlot(new BinSlot(out, i, 8 + i % 9 * 18, OUTPUT_Y + i / 9 * 18) {
                @Override
                public boolean mayPlace(ItemStack s) {
                    return false;
                }

                @Override
                public boolean mayPickup(Player p) {
                    return be == null || may(p, be, WarehouseRight.TAKE) && !be.keptFrom(getSlotIndex(), p.getUUID(), p.level().getGameTime());
                }
            });
        }
        for (int i = 0; i < BIN; i++) {
            addSlot(new BinSlot(in, i, 8 + i % 9 * 18, INPUT_Y + i / 9 * 18) {
                @Override
                public boolean mayPlace(ItemStack s) {
                    return super.mayPlace(s) && may(inv.player, be, WarehouseRight.DEPOSIT);
                }

                /** Le dépôt des autres y est aussi : reprendre, c'est prendre. */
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

    /** Côté client, tout est permis : le serveur corrige. */
    private static boolean may(Player p, @Nullable HubBlockEntity be, WarehouseRight right) {
        return be == null || !(p instanceof ServerPlayer sp) || WarehouseAccess.may(sp, be, right);
    }

    public BlockPos pos() {
        return pos;
    }

    @Override
    public String webScreen() {
        return SCREEN;
    }

    @Override
    public List<WebSlotZone> zones() {
        return List.of(new WebSlotZone("output", 7, OUTPUT_Y - 1, 9, 3), new WebSlotZone("input", 7, INPUT_Y - 1, 9, 3),
                new WebSlotZone("inventory", 7, INV_Y - 1, 9, 3), new WebSlotZone("hotbar", 7, INV_Y + 57, 9, 1));
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(p)) {
            return ItemStack.EMPTY;
        }
        ItemStack s = slot.getItem();
        ItemStack before = s.copy();
        if (!(index < OUT_END ? moveItemStackTo(s, OUT_END, slots.size(), true) : moveItemStackTo(s, BIN, OUT_END, false))) {
            return ItemStack.EMPTY;
        }
        if (s.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }

    /** Dépose tout l'inventaire sauf la barre, objet par objet. Rend combien de piles ont bougé. */
    int storeAll(Predicate<ItemStack> which) {
        int moved = 0;
        for (int i = OUT_END; i < OUT_END + 27; i++) {
            Slot slot = slots.get(i);
            ItemStack s = slot.getItem();
            if (!s.isEmpty() && which.test(s) && moveItemStackTo(s, BIN, OUT_END, false)) {
                if (s.isEmpty()) {
                    slot.setByPlayer(ItemStack.EMPTY);
                } else {
                    slot.setChanged();
                }
                moved++;
            }
        }
        broadcastChanges();
        return moved;
    }

    @Override
    public boolean stillValid(Player p) {
        return !(p instanceof ServerPlayer sp) || Guard.realPlayer(sp) && Guard.near(sp, p.level().dimension(), pos, 8.0)
                && p.level().getBlockEntity(pos) instanceof HubBlockEntity be && WarehouseAccess.may(sp, be, WarehouseRight.SEE);
    }
}
