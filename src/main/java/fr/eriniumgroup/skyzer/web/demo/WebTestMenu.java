package fr.eriniumgroup.skyzer.web.demo;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.web.HybridMenu;
import fr.eriniumgroup.skyzer.web.WebSlotZone;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/** Menu de démonstration hybride : un tampon 3 x 3 (vraies cases), l'inventaire et la barre ; le reste est une page. */
public final class WebTestMenu extends AbstractContainerMenu implements HybridMenu {

    public static final RegistryObject<MenuType<WebTestMenu>> TYPE = ModRegistries.MENUS.register("webtest",
            () -> IForgeMenuType.create((id, inv, buf) -> new WebTestMenu(id, inv)));

    private static final List<WebSlotZone> ZONES = List.of(
            new WebSlotZone("buffer", 61, 16, 3, 3),
            new WebSlotZone("inventory", 7, 83, 9, 3),
            new WebSlotZone("hotbar", 7, 141, 9, 1));

    private final Container buffer = new SimpleContainer(9);

    public WebTestMenu(int id, Inventory inv) {
        super(TYPE.get(), id);
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                addSlot(new Slot(buffer, r * 3 + c, 62 + c * 18, 17 + r * 18));
            }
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

    public static void encode(FriendlyByteBuf buf) {}

    /** Force le chargement de la classe : l'entrée du registre doit exister avant l'événement d'enregistrement. */
    public static void init() {}

    @Override
    public String webScreen() {
        return "webtest_hybrid";
    }

    @Override
    public int panelWidth() {
        return 176;
    }

    @Override
    public int panelHeight() {
        return 166;
    }

    @Override
    public List<WebSlotZone> zones() {
        return ZONES;
    }

    public Container buffer() {
        return buffer;
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        ItemStack ret = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (slot.hasItem()) {
            ItemStack s = slot.getItem();
            ret = s.copy();
            if (index < 9) {
                if (!moveItemStackTo(s, 9, slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveItemStackTo(s, 0, 9, false)) {
                return ItemStack.EMPTY;
            }
            if (s.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return ret;
    }

    @Override
    public boolean stillValid(Player p) {
        return true;
    }

    /** Rien ne disparaît, rien ne se double : le tampon est rendu au joueur à la fermeture. */
    @Override
    public void removed(Player p) {
        super.removed(p);
        clearContainer(p, buffer);
    }
}
