package fr.eriniumgroup.skyzer.warehouse.craft;

import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.web.HybridMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Menu dont les cases de recette sont des images (S8.1) : un clic les change, aucun objet n'y entre et aucun n'en sort. Seul
 * l'inventaire du joueur contient de vraies piles.
 */
public abstract class GhostMenu extends AbstractContainerMenu implements HybridMenu {

    private static final int BUCKET = 1000;
    protected static final int GRID_Y = 24, INV_Y = 112;
    public static final int PANEL_WIDTH = 176, PANEL_HEIGHT = INV_Y + 81, SIDE_WIDTH = 214;

    private final BlockPos pos;
    protected final ItemStackHandler ghosts;
    private final boolean counted;
    /** Quantité des gouttes, en mB : bien plus qu'une pile n'en montre. */
    private final int[] wet;
    /** Objet choisi dans la page : un clic main vide le pose. Connu du serveur seulement. */
    private ItemStack brush = ItemStack.EMPTY;

    protected GhostMenu(MenuType<?> type, int id, Inventory inv, BlockPos pos, int[] gridX, boolean counted) {
        super(type, id);
        this.pos = pos;
        this.counted = counted;
        this.ghosts = new ItemStackHandler(gridX.length * Card.GRID);
        this.wet = new int[gridX.length * Card.GRID];
        for (int i = 0; i < ghosts.getSlots(); i++) {
            int c = i % Card.GRID;
            addSlot(new SlotItemHandler(ghosts, i, gridX[i / Card.GRID] + c % 3 * 18, GRID_Y + c / 3 * 18) {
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

    @Nullable
    public ItemKey ghost(int i) {
        return ghosts.getStackInSlot(i).isEmpty() ? null : ItemKey.of(ghosts.getStackInSlot(i));
    }

    public final boolean drop(int i) {
        return counted && ghosts.getStackInSlot(i).getItem() instanceof DropItem;
    }

    public int count(int i) {
        if (drop(i)) {
            return wet[i];
        }
        return ghosts.getStackInSlot(i).getCount();
    }

    public void setGhost(int i, ItemStack s) {
        if (counted && s.getItem() instanceof DropItem) {
            wet[i] = s.getCount() <= 1 ? BUCKET : (int) Math.min(Cards.MAX_COUNT, s.getCount());
            ghosts.setStackInSlot(i, s.copyWithCount(1));
            return;
        }
        ghosts.setStackInSlot(i, s.isEmpty() ? ItemStack.EMPTY : s.copyWithCount(counted ? Math.max(1, Math.min(s.getCount(), s.getMaxStackSize())) : 1));
    }

    public void clearGhosts() {
        for (int i = 0; i < ghosts.getSlots(); i++) {
            ghosts.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    public ItemStack brush() {
        return brush;
    }

    public void setBrush(ItemStack s) {
        brush = s.isEmpty() ? ItemStack.EMPTY : s.copyWithCount(1);
    }

    /** Clic sur une image : l'objet tenu ou choisi s'y dessine ; sur le même objet, la quantité change ou la case se vide. */
    @Override
    public void clicked(int slot, int button, ClickType type, Player p) {
        if (slot < 0 || slot >= ghosts.getSlots()) {
            super.clicked(slot, button, type, p);
            return;
        }
        ItemStack was = ghosts.getStackInSlot(slot), held = getCarried().isEmpty() ? brush : getCarried();
        if (type == ClickType.QUICK_MOVE) {
            setGhost(slot, ItemStack.EMPTY);
        } else if (type != ClickType.PICKUP) {
            return;
        } else if (!held.isEmpty() && !ItemStack.isSameItemSameTags(was, held)) {
            setGhost(slot, button == 0 ? held : held.copyWithCount(1));
        } else if (drop(slot)) {
            int n = wet[slot] + (button == 0 ? BUCKET : -BUCKET) / 4;
            setGhost(slot, n <= 0 ? ItemStack.EMPTY : was.copyWithCount(n));
        } else if (!was.isEmpty()) {
            int n = counted ? was.getCount() + (button == 0 ? 1 : -1) : 0;
            setGhost(slot, n <= 0 ? ItemStack.EMPTY : was.copyWithCount(n));
        }
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack s, Slot slot) {
        return slot.index >= ghosts.getSlots() && super.canTakeItemForPickAll(s, slot);
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return slot.index >= ghosts.getSlots();
    }

    /** Maj + clic dans les poches : la pile n'y bouge pas. */
    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        return ItemStack.EMPTY;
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

    protected abstract boolean mine(WarehouseBlockEntity be);

    @Override
    public boolean stillValid(Player p) {
        return !(p instanceof ServerPlayer sp) || Guard.realPlayer(sp) && Guard.near(sp, p.level().dimension(), pos, 8.0)
                && p.level().getBlockEntity(pos) instanceof WarehouseBlockEntity be && mine(be) && WarehouseAccess.may(sp, be, WarehouseRight.MANAGE);
    }
}
