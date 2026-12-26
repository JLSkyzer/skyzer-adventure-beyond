package fr.eriniumgroup.skyzer.mixin.client;

import fr.eriniumgroup.skyzer.client.screens.skin.InventorySkin;
import fr.eriniumgroup.skyzer.client.screens.skin.MenuSkin;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Habillage des menus : les textures d'interface de Minecraft sont reconnues ici et redessinées par {@link MenuSkin}. */
@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsMixin {

    @Shadow
    abstract void innerBlit(ResourceLocation texture, int x1, int x2, int y1, int y2, int z, float minU, float maxU, float minV, float maxV);

    @Inject(method = "blitNineSliced(Lnet/minecraft/resources/ResourceLocation;IIIIIIIIIIII)V", at = @At("HEAD"), cancellable = true)
    private void skyzer$sliced(ResourceLocation texture, int x, int y, int w, int h, int left, int top, int right, int bottom,
                               int uw, int vh, int u, int v, CallbackInfo ci) {
        if ((MenuSkin.active() || InventorySkin.active()) && MenuSkin.sliced((GuiGraphics) (Object) this, texture, x, y, w, h, v)) {
            ci.cancel();
        }
    }

    @Inject(method = "innerBlit(Lnet/minecraft/resources/ResourceLocation;IIIIIFFFF)V", at = @At("HEAD"), cancellable = true)
    private void skyzer$plain(ResourceLocation texture, int x1, int x2, int y1, int y2, int z, float minU, float maxU, float minV,
                              float maxV, CallbackInfo ci) {
        if (InventorySkin.active()) {
            ResourceLocation own = InventorySkin.swap(texture);
            if (own != texture) {
                innerBlit(own, x1, x2, y1, y2, z, minU, maxU, minV, maxV);
                ci.cancel();
            }
            return;
        }
        if (MenuSkin.active() && MenuSkin.plain((GuiGraphics) (Object) this, texture, x1, x2, y1, y2, minU, minV,
                (t, a, b, c, d, u1, u2, v1, v2) -> innerBlit(t, a, b, c, d, z, u1, u2, v1, v2))) {
            ci.cancel();
        }
    }

    /** Les libellés gris foncé de l'inventaire, écrits par le jeu ou par un autre mod, sur fond de nuit. */
    @ModifyVariable(method = {"drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)I",
            "drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I"}, at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private int skyzer$label(int color) {
        return InventorySkin.active() ? InventorySkin.label(color) : color;
    }

    @Inject(method = "drawCenteredString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V", at = @At("HEAD"),
            cancellable = true)
    private void skyzer$title(Font font, Component text, int x, int y, int color, CallbackInfo ci) {
        if (MenuSkin.isTitle(text)) {
            MenuSkin.title((GuiGraphics) (Object) this, text, x, y);
            ci.cancel();
        }
    }
}
