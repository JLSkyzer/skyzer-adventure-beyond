package fr.eriniumgroup.skyzer.mixin.client;

import fr.eriniumgroup.skyzer.client.screens.skin.InventorySkin;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Dans l'inventaire habillé, la case survolée prend une teinte de cuivre au lieu d'un voile blanc. */
@Mixin(AbstractContainerScreen.class)
public abstract class SlotHighlightMixin {

    @ModifyVariable(method = "renderSlotHighlight(Lnet/minecraft/client/gui/GuiGraphics;IIII)V", at = @At("HEAD"), argsOnly = true,
            ordinal = 3, remap = false)
    private static int skyzer$tint(int color) {
        return InventorySkin.hover(color);
    }
}
