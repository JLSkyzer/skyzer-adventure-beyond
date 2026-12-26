package fr.eriniumgroup.skyzer.mixin.client;

import fr.eriniumgroup.skyzer.client.screens.skin.MenuSkin;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** En jeu, le voile gris des menus devient la nuit du mod. */
@Mixin(Screen.class)
public abstract class ScreenMixin {

    @ModifyConstant(method = "renderBackground", constant = @Constant(intValue = -1072689136), require = 0)
    private int skyzer$veilTop(int old) {
        return MenuSkin.active() ? 0xB8090D18 : old;
    }

    @ModifyConstant(method = "renderBackground", constant = @Constant(intValue = -804253680), require = 0)
    private int skyzer$veilBottom(int old) {
        return MenuSkin.active() ? 0xE00B0F1A : old;
    }
}
