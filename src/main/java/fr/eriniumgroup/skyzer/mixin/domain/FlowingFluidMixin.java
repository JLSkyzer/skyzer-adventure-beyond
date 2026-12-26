package fr.eriniumgroup.skyzer.mixin.domain;

import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Domaines : un liquide venu d'ailleurs s'arrête à la frontière. */
@Mixin(value = FlowingFluid.class, priority = 500)
public abstract class FlowingFluidMixin {

    @Inject(method = "spreadTo", at = @At("HEAD"), cancellable = true)
    private void skyzer$stopAtBorder(LevelAccessor accessor, BlockPos pos, BlockState state, Direction direction, FluidState fluid, CallbackInfo ci) {
        if (accessor instanceof Level level && TerrainGuard.crosses(level, pos.relative(direction.getOpposite()), pos)) {
            ci.cancel();
        }
    }
}
