package fr.eriniumgroup.skyzer.mixin.zone;

import fr.eriniumgroup.skyzer.protection.zone.ZoneFlag;
import fr.eriniumgroup.skyzer.protection.zone.ZoneService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zones {@code NO_FLUID_INFLOW} : un liquide venu de l'extérieur n'entre pas dans la zone. */
@Mixin(FlowingFluid.class)
public abstract class FlowingFluidMixin {

    @Inject(method = "spreadTo", at = @At("HEAD"), cancellable = true)
    private void skyzer$noInflow(LevelAccessor level, BlockPos pos, BlockState state, Direction direction, FluidState fluid, CallbackInfo ci) {
        if (ZoneService.hasFlag(level, pos, ZoneFlag.NO_FLUID_INFLOW)
                && !ZoneService.hasFlag(level, pos.relative(direction.getOpposite()), ZoneFlag.NO_FLUID_INFLOW)) {
            ci.cancel();
        }
    }
}
