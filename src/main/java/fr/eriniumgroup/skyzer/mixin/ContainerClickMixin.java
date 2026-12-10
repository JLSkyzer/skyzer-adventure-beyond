package fr.eriniumgroup.skyzer.mixin;

import fr.eriniumgroup.skyzer.actionlog.capture.ContainerTracker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Journal des actions : aucun événement Forge 47 ne signale un clic dans un menu. Sert à ne pas attribuer à un joueur
 * ce qu'un autre prend ou dépose dans le même conteneur.
 */
@Mixin(AbstractContainerMenu.class)
public abstract class ContainerClickMixin {

    @Inject(method = "clicked", at = @At("HEAD"))
    private void skyzer$avantClic(int slot, int button, ClickType type, Player player, CallbackInfo ci) {
        ContainerTracker.beforeClick((AbstractContainerMenu) (Object) this, player);
    }

    @Inject(method = "clicked", at = @At("RETURN"))
    private void skyzer$apresClic(int slot, int button, ClickType type, Player player, CallbackInfo ci) {
        ContainerTracker.afterClick((AbstractContainerMenu) (Object) this, player);
    }
}
