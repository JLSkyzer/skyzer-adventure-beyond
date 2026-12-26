package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Immersive Petroleum : les flammes d'un cocktail s'arrêtent à la frontière. */
@Pseudo
@Mixin(targets = "flaxbeard.immersivepetroleum.common.entity.MolotovItemEntity", remap = false)
public abstract class MolotovMixin {

    @Inject(method = "placeFire", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$noFire(BlockPos pos, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!TerrainGuard.allows(self.level(), pos, Actor.of(self), DomainAction.BUILD)) {
            ci.cancel();
        }
    }
}
