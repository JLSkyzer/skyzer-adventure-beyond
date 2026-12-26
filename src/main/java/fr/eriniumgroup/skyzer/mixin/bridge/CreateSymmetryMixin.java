package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.equipment.symmetryWand.SymmetryWandItem;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Create : la baguette de symétrie casse aussi en miroir ; chaque case est contrôlée. */
@Mixin(value = SymmetryWandItem.class, remap = false)
public abstract class CreateSymmetryMixin {

    @WrapOperation(method = "remove", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;", remap = true), remap = false)
    private static BlockState skyzer$nothingThere(Level level, BlockPos pos, Operation<BlockState> original, @Local(argsOnly = true) Player player) {
        return TerrainGuard.allows(level, pos, Actor.of(player), DomainAction.BUILD) ? original.call(level, pos) : Blocks.AIR.defaultBlockState();
    }
}
