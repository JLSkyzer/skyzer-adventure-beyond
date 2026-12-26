package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Immersive Engineering : une tourelle ne tire pas sur les gens et les bêtes du voisin. */
@Pseudo
@Mixin(targets = "blusunrize.immersiveengineering.common.blocks.metal.TurretBlockEntity", remap = false)
public abstract class TurretIeMixin {

    @Inject(method = "isValidTarget", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$peace(LivingEntity target, boolean sight, CallbackInfoReturnable<Boolean> cir) {
        if (!(target instanceof Enemy) && TerrainGuard.crosses(target.level(), ((BlockEntity) (Object) this).getBlockPos(), target.blockPosition())) {
            cir.setReturnValue(false);
        }
    }
}
