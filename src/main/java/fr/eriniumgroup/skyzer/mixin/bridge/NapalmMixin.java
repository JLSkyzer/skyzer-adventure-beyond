package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Immersive Petroleum : le napalm ne se propage dans aucun Domaine. */
@Pseudo
@Mixin(targets = "flaxbeard.immersivepetroleum.common.fluids.NapalmFluid", remap = false)
public abstract class NapalmMixin {

    @Inject(method = "processFire", at = @At("HEAD"), cancellable = true, remap = false)
    private static void skyzer$noFire(@Coerce Object fluid, Level level, BlockPos pos, CallbackInfo ci) {
        if (!TerrainGuard.unknown(level, pos, DomainAction.BUILD, "immersivepetroleum")) {
            ci.cancel();
        }
    }
}
