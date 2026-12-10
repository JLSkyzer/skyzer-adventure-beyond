package fr.eriniumgroup.skyzer.mixin;

import fr.eriniumgroup.skyzer.actionlog.capture.ContainerTracker;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Journal des actions : à la fermeture, une table d'enchantement ou une balise rend ses objets au joueur
 * ({@code removed}), avant l'événement de fermeture. Sans cette mesure, ce qu'il y avait posé passerait pour un dépôt.
 */
@Mixin(ServerPlayer.class)
public abstract class ContainerCloseMixin {

    @Inject(method = "doCloseContainer", at = @At("HEAD"))
    private void skyzer$avantFermeture(CallbackInfo ci) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        ContainerTracker.beforeGesture(self.containerMenu, self);
    }

    @Inject(method = "doCloseContainer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;removed(Lnet/minecraft/world/entity/player/Player;)V",
            shift = At.Shift.AFTER))
    private void skyzer$apresFermeture(CallbackInfo ci) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        ContainerTracker.afterGesture(self.containerMenu, self);
    }
}
