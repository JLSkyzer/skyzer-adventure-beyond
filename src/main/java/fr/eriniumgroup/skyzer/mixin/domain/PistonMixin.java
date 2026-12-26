package fr.eriniumgroup.skyzer.mixin.domain;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import fr.eriniumgroup.skyzer.protection.guard.GuardEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Domaines : ce qu'un piston collant ramène. L'événement de Forge part avant que la tête ne rentre : à cet instant le
 * calcul de structure échoue toujours, et rien ne dit quels blocs vont suivre. On le lit donc au vrai moment.
 */
@Mixin(PistonBaseBlock.class)
public abstract class PistonMixin {

    @WrapOperation(method = "moveBlocks", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;resolve()Z"))
    private boolean skyzer$ownBlocksOnly(PistonStructureResolver structure, Operation<Boolean> original, @Local(argsOnly = true) Level level,
                                         @Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) Direction facing, @Local(argsOnly = true) boolean extending) {
        return original.call(structure) && GuardEvents.pistonAllowed(level, pos, structure, extending ? facing : facing.getOpposite());
    }
}
