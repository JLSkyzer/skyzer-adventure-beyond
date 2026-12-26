package fr.eriniumgroup.skyzer.mixin.domain;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Domaines : le feu ne franchit pas une frontière, ni en brûlant un bloc voisin, ni en sautant plus loin. */
@Mixin(value = FireBlock.class, priority = 500)
public abstract class FireBlockMixin {

    // ajoutée par Forge, voir mixin.zone.FireBlockMixin
    @Inject(method = "tryCatchFire(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;ILnet/minecraft/util/RandomSource;ILnet/minecraft/core/Direction;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$keepOut(Level level, BlockPos pos, int chance, RandomSource random, int age, Direction face, CallbackInfo ci) {
        if (TerrainGuard.crosses(level, pos.relative(face), pos)) {
            ci.cancel();
        }
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/FireBlock;getIgniteOdds(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)I"))
    private int skyzer$noJump(FireBlock self, LevelReader reader, BlockPos to, Operation<Integer> original, @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) BlockPos from) {
        return TerrainGuard.crosses(level, from, to) ? 0 : original.call(self, reader, to);
    }
}
