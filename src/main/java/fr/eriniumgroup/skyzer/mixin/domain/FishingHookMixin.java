package fr.eriniumgroup.skyzer.mixin.domain;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Domaines : une canne à pêche ne tire pas les bêtes ni les cadres du voisin. */
@Mixin(value = FishingHook.class, priority = 500)
public abstract class FishingHookMixin {

    @Inject(method = "pullEntity", at = @At("HEAD"), cancellable = true)
    private void skyzer$noPull(Entity target, CallbackInfo ci) {
        FishingHook self = (FishingHook) (Object) this;
        if (!(target instanceof Player) && !self.level().isClientSide
                && !TerrainGuard.check(self.level(), target.blockPosition(), self.getPlayerOwner(), DomainAction.ENTITY)) {
            ci.cancel();
        }
    }
}
