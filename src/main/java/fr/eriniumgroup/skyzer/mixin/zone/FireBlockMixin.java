package fr.eriniumgroup.skyzer.mixin.zone;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.LevelReader;
import fr.eriniumgroup.skyzer.protection.zone.ZoneFlag;
import fr.eriniumgroup.skyzer.protection.zone.ZoneService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zones {@code NO_FIRE_SPREAD} : un feu dans la zone s'éteint, et rien dans la zone ne prend feu ni ne brûle. */
@Mixin(FireBlock.class)
public abstract class FireBlockMixin {

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void skyzer$noFireInZone(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (ZoneService.hasFlag(level, pos, ZoneFlag.NO_FIRE_SPREAD)) {
            level.removeBlock(pos, false);
            ci.cancel();
        }
    }

    // javap -s FireBlock : private void tryCatchFire(Level, BlockPos, int, RandomSource, int, Direction) est AJOUTÉE par Forge (vanilla : checkBurnOut à
    // 5 paramètres) : absente de la table de remappage, son nom est identique en dev et en production, donc remap = false
    @Inject(method = "tryCatchFire(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;ILnet/minecraft/util/RandomSource;ILnet/minecraft/core/Direction;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$noBurnInZone(Level level, BlockPos pos, int chance, RandomSource random, int age, Direction face, CallbackInfo ci) {
        if (ZoneService.hasFlag(level, pos, ZoneFlag.NO_FIRE_SPREAD)) {
            ci.cancel();
        }
    }

    /** Un feu du dehors ne saute pas dans la zone. */
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/FireBlock;getIgniteOdds(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)I"))
    private int skyzer$noJumpIntoZone(FireBlock self, LevelReader reader, BlockPos to, Operation<Integer> original, @Local(argsOnly = true) ServerLevel level) {
        return ZoneService.hasFlag(level, to, ZoneFlag.NO_FIRE_SPREAD) ? 0 : original.call(self, reader, to);
    }
}
