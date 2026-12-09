package fr.eriniumgroup.skyzer.essentials.util;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;

/** Établi portatif : reste valide loin de tout établi. */
public final class PortableCraftingMenu extends CraftingMenu {

    public PortableCraftingMenu(int id, Inventory inv, ContainerLevelAccess access) {
        super(id, inv, access);
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
