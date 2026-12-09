package fr.eriniumgroup.skyzer.essentials.inspect;

import fr.eriniumgroup.skyzer.essentials.EssentialsContent;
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
 * Inventaire d'un joueur en ligne : cases liées directement à l'inventaire de la cible (36 + 4 armure + main secondaire),
 * puis l'inventaire du staff. Modification seulement avec {@code skyzer_beyond.invsee.modify}.
 */
public final class InvseeMenu extends AbstractContainerMenu implements HybridMenu {

    public static final int PANEL_WIDTH = 204;
    public static final int PANEL_HEIGHT = 208;

    private static final List<WebSlotZone> ZONES = List.of(
            new WebSlotZone("target_main", 7, 17, 9, 4),
            new WebSlotZone("target_armor", 177, 17, 1, 4),
            new WebSlotZone("target_offhand", 177, 93, 1, 1),
            new WebSlotZone("inventory", 7, 129, 9, 4));

    private final boolean modify;
    @Nullable private final ServerPlayer target;

    public InvseeMenu(int id, Inventory staff, @Nullable ServerPlayer target, boolean modify) {
        super(EssentialsContent.INVSEE_MENU.get(), id);
        this.target = target;
        this.modify = modify;
        Container tc = target != null ? target.getInventory() : new SimpleContainer(41);
        // 0-35 : cases de la cible (3 rangées puis barre d'action), contiguës.
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(guarded(tc, 9 + r * 9 + c, 8 + c * 18, 18 + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            addSlot(guarded(tc, c, 8 + c * 18, 72));
        }
        // 36-39 : armure (tête en haut), 40 : main secondaire.
        for (int i = 0; i < 4; i++) {
            addSlot(guarded(tc, 39 - i, 178, 18 + i * 18));
        }
        addSlot(guarded(tc, 40, 178, 94));
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(staff, 9 + r * 9 + c, 8 + c * 18, 130 + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            addSlot(new Slot(staff, c, 8 + c * 18, 184));
        }
    }

    private Slot guarded(Container c, int idx, int x, int y) {
        return new Slot(c, idx, x, y) {
            @Override
            public boolean mayPlace(ItemStack s) {
                return modify && super.mayPlace(s);
            }

            @Override
            public boolean mayPickup(Player p) {
                return modify;
            }
        };
    }

    public boolean modifiable() {
        return modify;
    }

    @Override
    public String webScreen() {
        return "invsee";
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
        if (!modify) {
            return ItemStack.EMPTY;
        }
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack s = slot.getItem(), ret = s.copy();
        boolean ok = index < 41 ? moveItemStackTo(s, 41, slots.size(), true) : moveItemStackTo(s, 0, 36, false);
        if (!ok) {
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
        return target == null || (!target.hasDisconnected() && !target.isRemoved());
    }
}
