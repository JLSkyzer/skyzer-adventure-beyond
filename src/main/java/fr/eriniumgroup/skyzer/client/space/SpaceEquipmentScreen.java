package fr.eriniumgroup.skyzer.client.space;

import fr.eriniumgroup.skyzer.client.web.HybridWebScreen;
import fr.eriniumgroup.skyzer.space.equipment.SpaceEquipmentMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Écran de l'Équipement : cases réelles, le reste est la page {@code space_equipment}. */
public final class SpaceEquipmentScreen extends HybridWebScreen<SpaceEquipmentMenu> {

    public SpaceEquipmentScreen(SpaceEquipmentMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }
}
