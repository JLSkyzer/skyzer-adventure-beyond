package fr.eriniumgroup.skyzer.mixin.bridge;

import com.simibubi.create.content.kinetics.base.BlockBreakingKineticBlockEntity;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Create : foreuse et scie fixes ne cassent pas chez le voisin. */
@Mixin(value = BlockBreakingKineticBlockEntity.class, remap = false)
public abstract class CreateBreakerMixin {

    @Shadow(remap = false)
    protected BlockPos breakingPos;

    @Inject(method = "canBreak", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$stayHome(BlockState state, float hardness, CallbackInfoReturnable<Boolean> cir) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (breakingPos != null && !TerrainGuard.machine(self.getLevel(), self.getBlockPos(), breakingPos, DomainAction.BUILD, "create")) {
            cir.setReturnValue(false);
        }
    }
}
