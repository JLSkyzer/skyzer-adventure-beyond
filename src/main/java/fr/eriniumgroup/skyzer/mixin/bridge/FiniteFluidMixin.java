package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Supplementaries : la lumisène (inflammable) ne descend pas de {@code FlowingFluid}, elle s'arrête ici à la frontière. */
@Pseudo
@Mixin(targets = "net.mehvahdjukaar.supplementaries.common.fluids.FiniteFluid", remap = false)
public abstract class FiniteFluidMixin {

    @Inject(method = "getWantedSpreadDirections", at = @At("RETURN"), remap = false)
    private void skyzer$stopAtBorder(BlockGetter reader, BlockPos pos, BlockState state, CallbackInfoReturnable<Map<Direction, Integer>> cir) {
        if (reader instanceof Level level) {
            cir.getReturnValue().keySet().removeIf(side -> TerrainGuard.crosses(level, pos, pos.relative(side)));
        }
    }
}
