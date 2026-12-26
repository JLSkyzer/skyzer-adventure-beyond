package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Supplementaries : le boulet de canon n'émet aucun événement d'explosion. */
@Pseudo
@Mixin(targets = "net.mehvahdjukaar.supplementaries.common.misc.explosion.CannonBallExplosion", remap = false)
public abstract class CannonSupplementariesMixin {

    @Inject(method = "destroyBlockNoEffects", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$solid(BlockPos pos, Level level, Entity ball, int depth, @Coerce Object sounds, CallbackInfoReturnable<Boolean> cir) {
        if (!TerrainGuard.allows(level, pos, Actor.of(ball), DomainAction.BUILD)) {
            cir.setReturnValue(false);
        }
    }
}
