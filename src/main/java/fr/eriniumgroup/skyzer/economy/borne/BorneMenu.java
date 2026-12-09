package fr.eriniumgroup.skyzer.economy.borne;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.economy.Currency;
import fr.eriniumgroup.skyzer.economy.EconomyContent;
import fr.eriniumgroup.skyzer.web.HybridMenu;
import fr.eriniumgroup.skyzer.web.WebSlotZone;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Menu hybride de la Borne : case 0 = dépôt, 1-36 = inventaire du joueur. */
public final class BorneMenu extends AbstractContainerMenu implements HybridMenu {

    public static final int PANEL_WIDTH = 176;
    public static final int PANEL_HEIGHT = 166;
    public static final int SIDE_WIDTH = 212;

    private static final List<WebSlotZone> ZONES = List.of(
            new WebSlotZone("deposit", 79, 34, 1, 1),
            new WebSlotZone("inventory", 7, 83, 9, 3),
            new WebSlotZone("hotbar", 7, 141, 9, 1));

    private final BlockPos pos;
    private final Inventory inv;

    public BorneMenu(int id, Inventory inv, BlockPos pos) {
        super(EconomyContent.BORNE_MENU.get(), id);
        this.pos = pos;
        this.inv = inv;
        ServerPlayer sp = inv.player instanceof ServerPlayer s ? s : null;
        addSlot(new Slot(new DepositContainer(sp, "borne:" + pos.getX() + "," + pos.getY() + "," + pos.getZ()), 0, 80, 35) {
            @Override
            public boolean mayPlace(ItemStack s) {
                return container.canPlaceItem(0, s);
            }
        });
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(inv, 9 + r * 9 + c, 8 + c * 18, 84 + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            addSlot(new Slot(inv, c, 8 + c * 18, 142));
        }
    }

    public BlockPos pos() {
        return pos;
    }

    @Override
    public String webScreen() {
        return "borne";
    }

    @Override
    public int sideWidth() {
        return SIDE_WIDTH;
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
        if (index == 0 || !slot.hasItem() || !Currency.isCurrency(slot.getItem())) {
            return ItemStack.EMPTY;
        }
        ItemStack s = slot.getItem();
        ItemStack ret = s.copy();
        if (!moveItemStackTo(s, 0, 1, false)) {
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
        return p instanceof ServerPlayer sp
                ? p.level().getBlockState(pos).is(EconomyContent.BORNE.get()) && Guard.near(sp, p.level().dimension(), pos, 8.0)
                : p.level().getBlockState(pos).is(EconomyContent.BORNE.get());
    }
}
