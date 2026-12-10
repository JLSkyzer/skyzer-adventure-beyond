package fr.eriniumgroup.skyzer.exchange.trade;

import fr.eriniumgroup.skyzer.exchange.ExchangeConfig;
import fr.eriniumgroup.skyzer.exchange.ExchangeContent;
import fr.eriniumgroup.skyzer.web.HybridMenu;
import fr.eriniumgroup.skyzer.web.WebSlotZone;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Menu hybride d'un échange : 12 cases de sa propre garde (0-11), 12 de celle de l'autre en lecture seule (12-23), puis
 * l'inventaire du joueur (24-59).
 */
public final class TradeMenu extends AbstractContainerMenu implements HybridMenu {

    public static final String SCREEN = "trade";
    public static final int PANEL_WIDTH = 176;
    public static final int PANEL_HEIGHT = 190;
    public static final int SIDE_WIDTH = 160;

    private static final int THEIRS = 12;
    private static final int INVENTORY = 24;

    @Nullable
    private final TradeSession session;

    /** Côté client : cases fictives, remplies par la synchronisation du menu. */
    public TradeMenu(int id, Inventory inv) {
        this(id, inv, new SimpleContainer(12), new SimpleContainer(12), null);
    }

    TradeMenu(int id, Inventory inv, Container mine, Container theirs, @Nullable TradeSession session) {
        super(ExchangeContent.TRADE_MENU.get(), id);
        this.session = session;
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 4; c++) {
                addSlot(new Slot(mine, r * 4 + c, 8 + c * 18, 31 + r * 18) {
                    @Override
                    public boolean mayPlace(ItemStack s) {
                        return getContainerSlot() < ExchangeConfig.tradeSlots() && open();
                    }

                    @Override
                    public boolean mayPickup(Player p) {
                        return open();
                    }
                });
            }
        }
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 4; c++) {
                addSlot(new Slot(theirs, r * 4 + c, 96 + c * 18, 31 + r * 18) {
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
        }
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(inv, 9 + r * 9 + c, 8 + c * 18, 108 + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            addSlot(new Slot(inv, c, 8 + c * 18, 166));
        }
    }

    private boolean open() {
        return session == null || !session.closed();
    }

    @Nullable
    public TradeSession session() {
        return session;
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
    public List<WebSlotZone> zones() {
        return List.of(
                new WebSlotZone("my_offer", 7, 30, 4, 3),
                new WebSlotZone("their_offer", 95, 30, 4, 3),
                new WebSlotZone("inventory", 7, 107, 9, 3),
                new WebSlotZone("hotbar", 7, 165, 9, 1));
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || index >= THEIRS && index < INVENTORY || !open()) {
            return ItemStack.EMPTY;
        }
        ItemStack s = slot.getItem();
        ItemStack ret = s.copy();
        boolean moved = index < THEIRS
                ? moveItemStackTo(s, INVENTORY, slots.size(), true)
                : moveItemStackTo(s, 0, ExchangeConfig.tradeSlots(), false);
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
        if (!(p instanceof ServerPlayer sp) || session == null) {
            return true;
        }
        if (session.closed() || !sp.isAlive()) {
            return false;
        }
        ServerPlayer other = sp.server.getPlayerList().getPlayer(session.other(sp.getUUID()));
        return other != null && TradeService.reach(sp, other) == TradeService.RequestResult.SENT;
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        if (p instanceof ServerPlayer sp && session != null && !session.closed()) {
            TradeService.get(sp.server).cancelFor(sp, TradeService.CancelReason.CLOSED);
        }
    }
}
