package fr.eriniumgroup.skyzer.client.space;

import fr.eriniumgroup.skyzer.client.web.HybridWebScreen;
import fr.eriniumgroup.skyzer.space.equipment.EquipmentSlotKind;
import fr.eriniumgroup.skyzer.space.equipment.SpaceEquipmentMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Écran de l'Équipement : cases réelles, le reste est la page {@code space_equipment}. */
public final class SpaceEquipmentScreen extends HybridWebScreen<SpaceEquipmentMenu> {

    public SpaceEquipmentScreen(SpaceEquipmentMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    /** Une case vide dit ce qu'elle attend. */
    @Override
    protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        super.renderTooltip(g, mouseX, mouseY);
        if (hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.index < EquipmentSlotKind.SIZE && menu.getCarried().isEmpty()) {
            g.renderTooltip(font, Component.translatable("skyzer_beyond.space.equipment.slot." + menu.hint(hoveredSlot.index)), mouseX, mouseY);
        }
    }
}
