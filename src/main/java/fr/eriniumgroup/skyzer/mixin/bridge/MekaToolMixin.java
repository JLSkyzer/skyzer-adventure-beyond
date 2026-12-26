package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Mekanism : le Meka-Tool laboure et écorce en zone, case par case. */
@Pseudo
@Mixin(targets = "mekanism.common.content.gear.mekatool.ModuleFarmingUnit", remap = false)
public abstract class MekaToolMixin {

    @WrapOperation(method = "useAOE", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;m_7731_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z", remap = false), remap = false)
    private boolean skyzer$ownField(Level level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original, @Local(argsOnly = true) UseOnContext context) {
        return TerrainGuard.allows(level, pos, Actor.of(context.getPlayer()), DomainAction.BUILD) && original.call(level, pos, state, flags);
    }
}
