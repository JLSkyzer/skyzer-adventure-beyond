package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mekanism : tuyaux et câbles ne se branchent pas sur une machine du voisin. */
@Pseudo
@Mixin(targets = "mekanism.common.content.network.transmitter.Transmitter", remap = false)
public abstract class MekanismPipeMixin {

    @Shadow(remap = false)
    public abstract BlockPos getTilePos();

    @Shadow(remap = false)
    public abstract Level getTileWorld();

    @Inject(method = "getPossibleAcceptorConnection", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$ownMachine(Direction side, CallbackInfoReturnable<Boolean> cir) {
        Level level = getTileWorld();
        if (level != null && TerrainGuard.crosses(level, getTilePos(), getTilePos().relative(side))) {
            cir.setReturnValue(false);
        }
    }
}
