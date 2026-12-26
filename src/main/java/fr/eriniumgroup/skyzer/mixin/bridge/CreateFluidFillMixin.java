package fr.eriniumgroup.skyzer.mixin.bridge;

import com.simibubi.create.content.fluids.transfer.FluidFillingBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Create : pour la poulie à tuyau, une case du voisin est un mur. */
@Mixin(value = FluidFillingBehaviour.class, remap = false)
public abstract class CreateFluidFillMixin {

    @Inject(method = "getAtPos", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$wall(Level level, BlockPos pos, Fluid fluid, CallbackInfoReturnable<Object> cir) {
        BlockEntity self = ((BlockEntityBehaviour) (Object) this).blockEntity;
        if (!TerrainGuard.machine(level, self.getBlockPos(), pos, DomainAction.BUILD, "create")) {
            cir.setReturnValue(ModBridge.constant("com.simibubi.create.content.fluids.transfer.FluidFillingBehaviour$SpaceType", "BLOCKING"));
        }
    }
}
