package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Mystical Agriculture : la moissonneuse ne récolte pas les champs du voisin. */
@Pseudo
@Mixin(targets = "com.blakebr0.mysticalagriculture.tileentity.HarvesterTileEntity", remap = false)
public abstract class HarvesterMysticalMixin {

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;m_8055_(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;", remap = false), remap = false)
    private static BlockState skyzer$ownField(Level level, BlockPos target, Operation<BlockState> original, @Local(argsOnly = true, ordinal = 0) BlockPos home) {
        return TerrainGuard.machine(level, home, target, DomainAction.BUILD, "mysticalagriculture") ? original.call(level, target) : Blocks.AIR.defaultBlockState();
    }
}
