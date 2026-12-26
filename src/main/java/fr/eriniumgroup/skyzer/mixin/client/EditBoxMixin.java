package fr.eriniumgroup.skyzer.mixin.client;

import fr.eriniumgroup.skyzer.client.screens.skin.MenuSkin;
import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Champs de saisie des menus : cadre de nuit, liseré d'aube quand on y écrit. */
@Mixin(EditBox.class)
public abstract class EditBoxMixin {

    @ModifyConstant(method = "renderWidget", constant = @Constant(intValue = -1, ordinal = 0), require = 0)
    private int skyzer$focused(int old) {
        return MenuSkin.active() ? MenuSkin.DAWN : old;
    }

    @ModifyConstant(method = "renderWidget", constant = @Constant(intValue = -6250336), require = 0)
    private int skyzer$border(int old) {
        return MenuSkin.active() ? MenuSkin.BORDER : old;
    }

    @ModifyConstant(method = "renderWidget", constant = @Constant(intValue = -16777216), require = 0)
    private int skyzer$body(int old) {
        return MenuSkin.active() ? 0xFF0D1320 : old;
    }
}
