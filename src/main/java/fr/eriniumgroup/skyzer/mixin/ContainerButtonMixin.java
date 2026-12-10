package fr.eriniumgroup.skyzer.mixin;

import fr.eriniumgroup.skyzer.actionlog.capture.ContainerTracker;
import net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Journal des actions : les boutons de menu (prendre le livre d'un pupitre, enchanter) déplacent des objets sans clic
 * de case. Autour de l'appel plutôt qu'en tête de méthode : la tête passe aussi sur le fil réseau.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ContainerButtonMixin {

    @Shadow
    public ServerPlayer player;

    @Inject(method = "handleContainerButtonClick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;clickMenuButton(Lnet/minecraft/world/entity/player/Player;I)Z"))
    private void skyzer$avantBouton(ServerboundContainerButtonClickPacket packet, CallbackInfo ci) {
        ContainerTracker.beforeGesture(player.containerMenu, player);
    }

    @Inject(method = "handleContainerButtonClick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;clickMenuButton(Lnet/minecraft/world/entity/player/Player;I)Z",
            shift = At.Shift.AFTER))
    private void skyzer$apresBouton(ServerboundContainerButtonClickPacket packet, CallbackInfo ci) {
        ContainerTracker.afterGesture(player.containerMenu, player);
    }
}
