package fr.eriniumgroup.skyzer.mixin;

import fr.eriniumgroup.skyzer.essentials.combat.CombatLinger;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Retarde le départ d'un joueur qui quitte en plein combat ; le retour du joueur ou une expulsion y met fin. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class CombatLogoutMixin {

    @Shadow
    public ServerPlayer player;

    @Inject(method = "onDisconnect", at = @At("HEAD"), cancellable = true)
    private void skyzer$keepBody(Component reason, CallbackInfo ci) {
        if (CombatLinger.keep(player, reason)) {
            ci.cancel();
        }
    }

    @Inject(method = "disconnect", at = @At("HEAD"), cancellable = true)
    private void skyzer$releaseBody(Component reason, CallbackInfo ci) {
        if (CombatLinger.release(player)) {
            ci.cancel();
        }
    }
}
