package fr.eriniumgroup.skyzer.messenger.terminal;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.messenger.MessengerContent;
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
import net.minecraftforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Menu hybride des deux terminaux : tampon de 18 cases (absent d'un terminal public), inventaire du joueur ; la page
 * dessine le reste (catalogue, panier, statut des Messagers) dans un panneau latéral. Disposition du cadre (176 x 166) :
 * titre, tampon (7, 24) sur 9 x 2, barre d'état puis inventaire comme à la Borne.
 */
public final class TerminalMenu extends AbstractContainerMenu implements HybridMenu {

    public static final int PANEL_WIDTH = 176;
    public static final int PANEL_HEIGHT = 166;
    public static final int SIDE_WIDTH = 340;

    public static final String ORDER_SCREEN = "terminal_commande";
    public static final String SHIPPING_SCREEN = "shipping_terminal";

    private final BlockPos pos;
    private final boolean shipping;
    private final boolean hasBuffer;
    private final int bufferSlots;
    private final int upgradeStart;
    private Runnable upgradeSync = () -> {};

    /** @param buffer le tampon du terminal côté serveur ; {@code null} côté client (cases fictives synchronisées). */
    public TerminalMenu(int id, Inventory inv, BlockPos pos, boolean shipping, boolean hasBuffer, @Nullable IItemHandler buffer) {
        this(id, inv, pos, shipping, hasBuffer, buffer, null);
    }

    /** @param upgrades les cases d'amélioration côté serveur ; absentes d'un terminal sans tampon. */
    public TerminalMenu(int id, Inventory inv, BlockPos pos, boolean shipping, boolean hasBuffer, @Nullable IItemHandler buffer,
                        @Nullable IItemHandler upgrades) {
        super(MessengerContent.TERMINAL_MENU.get(), id);
        this.pos = pos;
        this.shipping = shipping;
        this.hasBuffer = hasBuffer;
        if (hasBuffer) {
            IItemHandler h = buffer != null ? buffer : new ItemStackHandler(AbstractTerminalBlockEntity.BUFFER_SLOTS) {
                @Override
                public boolean isItemValid(int slot, ItemStack stack) {
                    return shipping; // côté client : le serveur décide du filtre
                }
            };
            for (int r = 0; r < 2; r++) {
                for (int c = 0; c < 9; c++) {
                    addSlot(new SlotItemHandler(h, r * 9 + c, 8 + c * 18, 25 + r * 18));
                }
            }
        }
        this.bufferSlots = hasBuffer ? AbstractTerminalBlockEntity.BUFFER_SLOTS : 0;
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(inv, 9 + r * 9 + c, 8 + c * 18, 84 + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            addSlot(new Slot(inv, c, 8 + c * 18, 142));
        }
        // Après l'inventaire : les index du tampon et de l'inventaire ne changent pas.
        this.upgradeStart = slots.size();
        if (hasBuffer) {
            IItemHandler u = upgrades != null ? upgrades : new ItemStackHandler(AbstractTerminalBlockEntity.UPGRADE_SLOTS) {
                @Override
                public boolean isItemValid(int slot, ItemStack stack) {
                    return MessengerUpgrades.effectOf(stack).isPresent();
                }
            };
            for (int i = 0; i < AbstractTerminalBlockEntity.UPGRADE_SLOTS; i++) {
                addSlot(new SlotItemHandler(u, i, 98 + i * 18, 64));
            }
        }
    }

    /** Appelé côté serveur à chaque synchronisation : une pile agrandie en place ne prévient pas son inventaire. */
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

    public BlockPos pos() {
        return pos;
    }

    public boolean shipping() {
        return shipping;
    }

    public boolean hasBuffer() {
        return hasBuffer;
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
        List<WebSlotZone> z = new ArrayList<>();
        if (hasBuffer) {
            z.add(new WebSlotZone("buffer", 7, 24, 9, 2));
            z.add(new WebSlotZone("upgrades", 97, 63, 4, 1));
        }
        z.add(new WebSlotZone("inventory", 7, 83, 9, 3));
        z.add(new WebSlotZone("hotbar", 7, 141, 9, 1));
        return z;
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
        if (index < bufferSlots || index >= upgradeStart) {
            moved = moveItemStackTo(s, bufferSlots, upgradeStart, true);
        } else if (upgradeStart < slots.size() && MessengerUpgrades.effectOf(s).isPresent()
                && moveItemStackTo(s, upgradeStart, slots.size(), false)) {
            moved = true;
        } else {
            moved = bufferSlots > 0 && moveItemStackTo(s, 0, bufferSlots, false);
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
        return p.level().getBlockEntity(pos) instanceof AbstractTerminalBlockEntity be && TerminalHandlers.mayUse(sp, be);
    }
}
