package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vazkii.botania.common.item.rod.TerraFirmaRodItem;

/** Botania : le bâton de terraformation, case par case. */
@Mixin(value = TerraFirmaRodItem.class, remap = false)
public abstract class BotaniaTerraformMixin {

    @WrapOperation(method = "terraform", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z", remap = true), remap = false)
    private boolean skyzer$ownHills(Level level, BlockPos pos, BlockState state, Operation<Boolean> original, @Local(argsOnly = true) Player player) {
        return TerrainGuard.allows(level, pos, Actor.of(player), DomainAction.BUILD) && original.call(level, pos, state);
    }
}
