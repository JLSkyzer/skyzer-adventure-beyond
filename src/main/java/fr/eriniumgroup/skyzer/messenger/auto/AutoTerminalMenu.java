package fr.eriniumgroup.skyzer.messenger.auto;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.messenger.upgrade.MessengerUpgrades;
import fr.eriniumgroup.skyzer.web.HybridMenu;
import fr.eriniumgroup.skyzer.web.WebSlotZone;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import fr.eriniumgroup.skyzer.messenger.terminal.HandlerSlot;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Menu hybride des terminaux automatiques, même cadre que les manuels (176 x 166, panneau de 340) : tampon de 9 cases,
 * 4 cases d'amélioration, inventaire. Tout le reste (réglages, énergie, statut) est dans la page.
 */
public final class AutoTerminalMenu extends AbstractContainerMenu implements HybridMenu {

    public static final int PANEL_WIDTH = 176;
    public static final int PANEL_HEIGHT = 166;
    public static final int SIDE_WIDTH = 340;

    public static final String ORDER_SCREEN = "auto_order_terminal";
    public static final String SHIPPING_SCREEN = "auto_shipping_terminal";

    private static final int BUFFER = AbstractAutoTerminalBlockEntity.AUTO_BUFFER_SLOTS;

    private final BlockPos pos;
    private final boolean shipping;
    private final int upgradeStart;
    private Runnable upgradeSync = () -> {};

    /** @param buffer et {@code upgrades} : les cases côté serveur ; {@code null} côté client. */
    public AutoTerminalMenu(int id, Inventory inv, BlockPos pos, boolean shipping, @Nullable IItemHandler buffer,
                            @Nullable IItemHandler upgrades) {
        super(AutoContent.MENU.get(), id);
        this.pos = pos;
        this.shipping = shipping;
        IItemHandler b = buffer != null ? buffer : new ItemStackHandler(BUFFER) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return shipping; // côté client : le serveur décide du filtre
            }
        };
        for (int c = 0; c < BUFFER; c++) {
            addSlot(new HandlerSlot(b, c, 8 + c * 18, 25));
        }
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(inv, 9 + r * 9 + c, 8 + c * 18, 84 + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            addSlot(new Slot(inv, c, 8 + c * 18, 142));
        }
        this.upgradeStart = slots.size();
        IItemHandler u = upgrades != null ? upgrades : new ItemStackHandler(4) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return MessengerUpgrades.effectOf(stack).isPresent();
            }
        };
        for (int i = 0; i < 4; i++) {
            addSlot(new HandlerSlot(u, i, 98 + i * 18, 64));
        }
    }

    public BlockPos pos() {
        return pos;
    }

    public void onUpgradeSync(Runnable r) {
        this.upgradeSync = r;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        upgradeSync.run();
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        upgradeSync.run();
    }

    @Override
    public String webScreen() {
        return shipping ? SHIPPING_SCREEN : ORDER_SCREEN;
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
        return List.of(new WebSlotZone("buffer", 7, 24, 9, 1), new WebSlotZone("upgrades", 97, 63, 4, 1),
                new WebSlotZone("inventory", 7, 83, 9, 3), new WebSlotZone("hotbar", 7, 141, 9, 1));
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack s = slot.getItem();
        ItemStack ret = s.copy();
        boolean moved;
        if (index < BUFFER || index >= upgradeStart) {
            moved = moveItemStackTo(s, BUFFER, upgradeStart, true);
        } else if (MessengerUpgrades.effectOf(s).isPresent() && moveItemStackTo(s, upgradeStart, slots.size(), false)) {
            moved = true;
        } else {
            moved = moveItemStackTo(s, 0, BUFFER, false);
        }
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
        if (!(p instanceof ServerPlayer sp)) {
            return true;
        }
        if (!Guard.realPlayer(sp) || !Guard.near(sp, p.level().dimension(), pos, 8.0)) {
            return false;
        }
        return p.level().getBlockEntity(pos) instanceof AbstractAutoTerminalBlockEntity be && be.canManage(sp);
    }
}
