package fr.eriniumgroup.skyzer.mixin.client;

import com.mojang.blaze3d.vertex.Tesselator;
import fr.eriniumgroup.skyzer.client.screens.skin.MenuSkin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.gui.widget.ScrollPanel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** La fiche d'un mod dans l'écran des mods de Forge : panneau de nuit à la place de la terre. */
@Mixin(value = ScrollPanel.class, remap = false)
public abstract class ScrollPanelMixin {

    @Shadow @Final protected int top;
    @Shadow @Final protected int bottom;
    @Shadow @Final protected int left;
    @Shadow @Final protected int right;
    @Shadow @Final private int barColor;
    @Shadow @Final private int barBorderColor;

    @Inject(method = "drawBackground", at = @At("HEAD"), cancellable = true)
    private void skyzer$panel(GuiGraphics g, Tesselator tess, float partial, CallbackInfo ci) {
        if (MenuSkin.active()) {
            MenuSkin.box(g, left, top, right - left, bottom - top, 0xB0090D17, MenuSkin.BORDER, false);
            g.flush();
            ci.cancel();
        }
    }

    @Redirect(method = {"render", "m_88315_"}, require = 0,
            at = @At(value = "FIELD", target = "Lnet/minecraftforge/client/gui/widget/ScrollPanel;barColor:I"))
    private int skyzer$thumbShade(ScrollPanel panel) {
        return MenuSkin.active() ? 0xFF8A4326 : barColor;
    }

    @Redirect(method = {"render", "m_88315_"}, require = 0,
            at = @At(value = "FIELD", target = "Lnet/minecraftforge/client/gui/widget/ScrollPanel;barBorderColor:I"))
    private int skyzer$thumb(ScrollPanel panel) {
        return MenuSkin.active() ? MenuSkin.DAWN : barBorderColor;
    }
}
