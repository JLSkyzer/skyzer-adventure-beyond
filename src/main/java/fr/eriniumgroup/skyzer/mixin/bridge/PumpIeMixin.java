package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Immersive Engineering : la pompe ne vide pas le bassin du voisin. */
@Pseudo
@Mixin(targets = "blusunrize.immersiveengineering.common.blocks.metal.FluidPumpBlockEntity", remap = false)
public abstract class PumpIeMixin {

    @WrapOperation(method = "tickServer", at = @At(value = "INVOKE", target = "Lblusunrize/immersiveengineering/common/util/Utils;drainFluidBlock(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraftforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/minecraftforge/fluids/FluidStack;", remap = false), remap = false)
    private FluidStack skyzer$ownPond(Level level, BlockPos pos, IFluidHandler.FluidAction action, Operation<FluidStack> original) {
        return TerrainGuard.machine(level, ((BlockEntity) (Object) this).getBlockPos(), pos, DomainAction.BUILD, "immersiveengineering") ? original.call(level, pos, action) : FluidStack.EMPTY;
    }

    @WrapOperation(method = "tickServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;m_46597_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z", remap = false), remap = false)
    private boolean skyzer$noFilling(Level level, BlockPos pos, BlockState state, Operation<Boolean> original) {
        return TerrainGuard.machine(level, ((BlockEntity) (Object) this).getBlockPos(), pos, DomainAction.BUILD, "immersiveengineering") && original.call(level, pos, state);
    }
}
