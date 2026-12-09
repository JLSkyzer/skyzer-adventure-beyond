package fr.eriniumgroup.skyzer.shop.web;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.shop.ShopContent;
import fr.eriniumgroup.skyzer.shop.ShopPermissions;
import fr.eriniumgroup.skyzer.web.HybridMenu;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSlotZone;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Menu hybride de l'éditeur du catalogue : une case « modèle » (l'objet déposé donne l'identifiant et le NBT de
 * l'article, relus par le serveur dans cette case, jamais depuis la page) et l'inventaire du joueur. La case est rendue
 * à la fermeture. {@code pos} est le Comptoir d'où l'éditeur a été ouvert (absent si ouvert par commande).
 */
public final class ShopEditorMenu extends AbstractContainerMenu implements HybridMenu {

    public static final int PANEL_WIDTH = 420;
    public static final int PANEL_HEIGHT = 240;

    public static final String SCREEN = "shop_editor";

    /** Disposition tenant dans 240 unités : la hauteur minimale d'une interface de Minecraft. */
    public static final List<WebSlotZone> ZONES = List.of(
            new WebSlotZone("template", 131, 21, 1, 1),
            new WebSlotZone("inventory", 130, 156, 9, 4));

    @Nullable private final BlockPos pos;
    private final Inventory inv;
    private final SimpleContainer template = new SimpleContainer(1) {
        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            onTemplateChanged();
        }
    };

    public ShopEditorMenu(int id, Inventory inv, @Nullable BlockPos pos) {
        super(ShopContent.EDITOR_MENU.get(), id);
        this.pos = pos;
        this.inv = inv;
        addSlot(new Slot(template, 0, 132, 22));
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(inv, 9 + r * 9 + c, 131 + c * 18, 157 + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            addSlot(new Slot(inv, c, 131 + c * 18, 157 + 3 * 18));
        }
    }

    @Nullable
    public BlockPos pos() {
        return pos;
    }

    /** Copie de l'objet modèle (vide si la case l'est). */
    public ItemStack template() {
        return template.getItem(0).copy();
    }

    /** Pousse le modèle à la page (différence) quand la case change ; sans effet côté client. */
    private void onTemplateChanged() {
        if (inv == null || !(inv.player instanceof ServerPlayer sp)) {
            return;
        }
        JsonObject patch = new JsonObject();
        ItemStack t = template();
        if (t.isEmpty()) {
            patch.add("template", com.google.gson.JsonNull.INSTANCE);
        } else {
            patch.add("template", WebJson.item(t));
        }
        WebNet.patch(sp, SCREEN, patch);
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
    public List<WebSlotZone> zones() {
        return ZONES;
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack s = slot.getItem();
        ItemStack ret = s.copy();
        boolean moved = index == 0 ? moveItemStackTo(s, 1, slots.size(), true) : moveItemStackTo(s, 0, 1, false);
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
    public void removed(Player p) {
        super.removed(p);
        clearContainer(p, template);
    }

    @Override
    public boolean stillValid(Player p) {
        if (!(p instanceof ServerPlayer sp)) {
            return true;
        }
        if (!Guard.realPlayer(sp) || !ShopPermissions.canEdit(sp)) {
            return false;
        }
        return pos == null || (p.level().getBlockState(pos).is(ShopContent.COMPTOIR.get()) && Guard.near(sp, p.level().dimension(), pos, 8.0));
    }
}
