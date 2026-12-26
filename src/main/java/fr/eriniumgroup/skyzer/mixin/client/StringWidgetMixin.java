package fr.eriniumgroup.skyzer.mixin.client;

import fr.eriniumgroup.skyzer.client.screens.skin.MenuSkin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Certains écrans (télémétrie, crédits, déconnexion) posent leur titre en composant de texte plutôt qu'en le dessinant. */
@Mixin(StringWidget.class)
public abstract class StringWidgetMixin extends AbstractWidget {

    private StringWidgetMixin(int x, int y, int w, int h, Component text) {
        super(x, y, w, h, text);
    }

    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void skyzer$title(GuiGraphics g, int mouseX, int mouseY, float partial, CallbackInfo ci) {
        if (MenuSkin.sameAsTitle(getMessage())) {
            MenuSkin.title(g, getMessage(), getX() + getWidth() / 2, getY() + (getHeight() - 9) / 2);
            ci.cancel();
        }
    }
}
