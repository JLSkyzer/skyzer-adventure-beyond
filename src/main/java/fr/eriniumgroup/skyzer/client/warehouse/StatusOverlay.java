package fr.eriniumgroup.skyzer.client.warehouse;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.net.BlockStatus;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/** Sous le viseur : ce qui manque au bloc de l'Entrepôt que l'on regarde. Rien quand tout va bien. */
final class StatusOverlay {

    private StatusOverlay() {}

    static void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.screen != null || mc.level == null || !(mc.hitResult instanceof BlockHitResult hit)
                || !(mc.level.getBlockEntity(hit.getBlockPos()) instanceof WarehouseBlockEntity be) || be.status() == BlockStatus.OK) {
            return;
        }
        Component text = Texts.tr("warehouse.status." + be.status().id());
        int w = mc.font.width(text), x = width / 2 - w / 2, y = height / 2 + 14;
        g.fill(x - 5, y - 4, x + w + 5, y + 12, 0xC00B0F1A);
        g.fill(x - 5, y + 12, x + w + 5, y + 13, 0xFFFF7A45);
        g.drawString(mc.font, text, x, y, 0xFFFFC9A8, false);
    }
}
