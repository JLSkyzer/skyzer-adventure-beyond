package fr.eriniumgroup.skyzer.mixin.client;

import fr.eriniumgroup.skyzer.client.screens.skin.MenuSkin;
import net.minecraft.client.gui.components.AbstractScrollWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Textes à défilement (télémétrie, expériences) : cadre de nuit et barre d'aube. */
@Mixin(AbstractScrollWidget.class)
public abstract class ScrollWidgetMixin {

    @ModifyConstant(method = "renderBorder", constant = {@Constant(intValue = -1), @Constant(intValue = -6250336)}, require = 0)
    private int skyzer$border(int old) {
        return MenuSkin.active() ? MenuSkin.BORDER : old;
    }

    @ModifyConstant(method = "renderBorder", constant = @Constant(intValue = -16777216), require = 0)
    private int skyzer$body(int old) {
        return MenuSkin.active() ? 0xE6090D17 : old;
    }

    @ModifyConstant(method = "renderScrollBar", constant = @Constant(intValue = -8355712), require = 0)
    private int skyzer$thumbShade(int old) {
        return MenuSkin.active() ? 0xFF8A4326 : old;
    }

    @ModifyConstant(method = "renderScrollBar", constant = @Constant(intValue = -4144960), require = 0)
    private int skyzer$thumb(int old) {
        return MenuSkin.active() ? MenuSkin.DAWN : old;
    }
}
