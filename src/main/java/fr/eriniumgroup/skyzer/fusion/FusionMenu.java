package fr.eriniumgroup.skyzer.fusion;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.web.HybridMenu;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSlotZone;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.SlotItemHandler;

import javax.annotation.Nonnull;
import java.util.List;

/** Menu hybride du noyau : cases 0-5 entrées, 6-8 Cœurs, 9-12 sorties, puis l'inventaire du joueur. */
public final class FusionMenu extends AbstractContainerMenu implements HybridMenu {

    public static final int PANEL_WIDTH = 176;
    public static final int PANEL_HEIGHT = 166;
    public static final int SIDE_WIDTH = 150;

    private static final List<WebSlotZone> ZONES = List.of(
            new WebSlotZone("inputs", 7, 18, 3, 2),
            new WebSlotZone("hearts", 7, 58, 3, 1),
            new WebSlotZone("outputs", 133, 18, 2, 2),
            new WebSlotZone("inventory", 7, 83, 9, 3),
            new WebSlotZone("hotbar", 7, 141, 9, 1));

    private final BlockPos pos;
    private final Inventory inv;
    private int ticks;

    public FusionMenu(int id, Inventory inv, BlockPos pos) {
        super(FusionContent.MENU.get(), id);
        this.pos = pos;
        this.inv = inv;
        // côté client le contenu arrive par la synchronisation des cases
        FusionInventory items = !inv.player.level().isClientSide
                && inv.player.level().getBlockEntity(pos) instanceof FusionCoreBlockEntity core
                ? core.inventory() : new FusionInventory();
        for (int i = 0; i < FusionInventory.INPUTS; i++) {
            addSlot(new MachineSlot(items, i, 8 + (i % 3) * 18, 19 + (i / 3) * 18));
        }
        for (int i = 0; i < FusionRecipe.HEART_SLOTS; i++) {
            addSlot(new MachineSlot(items, FusionInventory.FIRST_HEART + i, 8 + i * 18, 59));
        }
        for (int i = 0; i < FusionInventory.OUTPUTS; i++) {
            addSlot(new MachineSlot(items, FusionInventory.FIRST_OUTPUT + i, 134 + (i % 2) * 18, 19 + (i / 2) * 18) {
                @Override
                public boolean mayPlace(@Nonnull ItemStack stack) {
                    return false;
                }
            });
        }
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(inv, 9 + r * 9 + c, 8 + c * 18, 84 + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            addSlot(new Slot(inv, c, 8 + c * 18, 142));
        }
    }

    /** {@code SlotItemHandler} ignore {@code setChanged} : sans lui le noyau ne verrait pas les piles fusionnées. */
    private static class MachineSlot extends SlotItemHandler {
        private final FusionInventory items;

        MachineSlot(FusionInventory items, int index, int x, int y) {
            super(items, index, x, y);
            this.items = items;
        }

        @Override
        public void setChanged() {
            items.touch(getSlotIndex());
        }
    }

    public BlockPos pos() {
        return pos;
    }

    @Override
    public String webScreen() {
        return FusionWebActions.SCREEN;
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
    public List<WebSlotZone> zones() {
        return ZONES;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (++ticks % 10 == 0 && inv.player instanceof ServerPlayer sp
                && sp.level().getBlockEntity(pos) instanceof FusionCoreBlockEntity core) {
            WebNet.push(sp, FusionWebActions.SCREEN, FusionState.of(core));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack s = slot.getItem();
        ItemStack ret = s.copy();
        int machine = FusionInventory.SIZE;
        boolean moved = index < machine ? moveItemStackTo(s, machine, slots.size(), true)
                // les Cœurs vont d'abord à leur case, le reste aux entrées
                : moveItemStackTo(s, FusionInventory.FIRST_HEART, FusionInventory.FIRST_OUTPUT, false)
                || moveItemStackTo(s, 0, FusionInventory.INPUTS, false);
        if (!moved) {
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
    public boolean stillValid(Player p) {
        boolean core = p.level().getBlockState(pos).is(FusionContent.CORE.get());
        return p instanceof ServerPlayer sp ? core && Guard.near(sp, p.level().dimension(), pos, 8.0) : core;
    }
}
