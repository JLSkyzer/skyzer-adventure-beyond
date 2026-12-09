package fr.eriniumgroup.skyzer.mixin;

import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.essentials.EssentialsPermissions;
import fr.eriniumgroup.skyzer.essentials.util.Hidden;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Un joueur invisible n'est suivi (donc affiché) que par le staff : aucun événement Forge 47 n'empêche le suivi. */
@Mixin(Entity.class)
public abstract class VanishTrackingMixin {

    @Inject(method = "broadcastToPlayer", at = @At("HEAD"), cancellable = true)
    private void skyzer$vanish(ServerPlayer spectator, CallbackInfoReturnable<Boolean> cir) {
        Object self = this;
        if (self instanceof ServerPlayer p && p != spectator && Hidden.isHidden(p)
                && !Perms.isStaff(spectator) && !Perms.get(spectator, EssentialsPermissions.VANISH_SEE)) {
            cir.setReturnValue(false);
        }
    }
}
