package fr.eriniumgroup.skyzer.mixin.client;

import fr.eriniumgroup.skyzer.client.screens.skin.MenuSkin;
import net.minecraft.client.gui.components.AbstractSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Listes des menus : barre de défilement et ligne choisie aux couleurs du mod. */
@Mixin(AbstractSelectionList.class)
public abstract class SelectionListMixin {

    @ModifyConstant(method = "render", constant = @Constant(intValue = -8355712), require = 0)
    private int skyzer$thumbShade(int old) {
        return MenuSkin.active() ? 0xFF8A4326 : old;
    }

    @ModifyConstant(method = "render", constant = @Constant(intValue = -4144960), require = 0)
    private int skyzer$thumb(int old) {
        return MenuSkin.active() ? MenuSkin.DAWN : old;
    }

    @ModifyVariable(method = "renderSelection", at = @At("HEAD"), argsOnly = true, ordinal = 3, require = 0)
    private int skyzer$selectionEdge(int old) {
        return MenuSkin.active() ? MenuSkin.DAWN : old;
    }

    @ModifyVariable(method = "renderSelection", at = @At("HEAD"), argsOnly = true, ordinal = 4, require = 0)
    private int skyzer$selectionBody(int old) {
        return MenuSkin.active() ? 0xFF161F33 : old;
    }
}
