package fr.eriniumgroup.skyzer.mixin.domain;

import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DropperBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Domaines : un distributeur ou un dropper n'agit pas de l'autre côté d'une frontière. */
@Mixin(value = {DispenserBlock.class, DropperBlock.class}, priority = 500)
public abstract class DispenserMixin {

    @Inject(method = "dispenseFrom", at = @At("HEAD"), cancellable = true)
    private void skyzer$stayHome(ServerLevel level, BlockPos pos, CallbackInfo ci) {
        if (TerrainGuard.crosses(level, pos, pos.relative(level.getBlockState(pos).getValue(DispenserBlock.FACING)))) {
            ci.cancel();
        }
    }
}
