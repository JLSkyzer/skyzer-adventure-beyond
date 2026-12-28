package fr.eriniumgroup.skyzer.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.eriniumgroup.skyzer.client.web.WebPageHost;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Pas d'affichage de jeu sous une page qui occupe la fenêtre. À la source et non par {@code RenderGuiEvent} : Gnetum garde cet
 * affichage en image et la repose même quand l'événement est annulé.
 */
@Mixin(GameRenderer.class)
abstract class GameRendererHudMixin {

    @WrapOperation(method = "render(FJZ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;render(Lnet/minecraft/client/gui/GuiGraphics;F)V"))
    private void skyzer$underPage(Gui gui, GuiGraphics g, float partialTick, Operation<Void> original) {
        if (!WebPageHost.coversHud()) {
            original.call(gui, g, partialTick);
        }
    }
}
