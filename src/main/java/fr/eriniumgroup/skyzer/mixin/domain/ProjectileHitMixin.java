package fr.eriniumgroup.skyzer.mixin.domain;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Domaines : un projectile étranger ne déclenche rien sur le bloc touché (TNT allumée, cible, fruit cassé). */
@Mixin(value = BlockBehaviour.BlockStateBase.class, priority = 500)
public abstract class ProjectileHitMixin {

    @Inject(method = "onProjectileHit", at = @At("HEAD"), cancellable = true)
    private void skyzer$inert(Level level, BlockState state, BlockHitResult hit, Projectile projectile, CallbackInfo ci) {
        // sans message : toute flèche plantée dans un mur passe ici
        if (!TerrainGuard.free(level, hit.getBlockPos()) && !TerrainGuard.allows(level, hit.getBlockPos(), Actor.of(projectile), DomainAction.BUILD)) {
            ci.cancel();
        }
    }
}
