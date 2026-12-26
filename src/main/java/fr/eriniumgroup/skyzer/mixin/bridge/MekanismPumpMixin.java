package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mekanism : pompe et remplisseur de fluide s'arrêtent à la frontière. */
@Pseudo
@Mixin(targets = {
        "mekanism.common.tile.machine.TileEntityElectricPump",
        "mekanism.common.tile.machine.TileEntityFluidicPlenisher"}, remap = false)
public abstract class MekanismPumpMixin {

    @Inject(method = {"suck(Lnet/minecraft/core/BlockPos;ZZ)Z", "canReplace"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$ownPond(BlockPos pos, boolean a, boolean b, CallbackInfoReturnable<Boolean> cir) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (!TerrainGuard.machine(self.getLevel(), self.getBlockPos(), pos, DomainAction.BUILD, "mekanism")) {
            cir.setReturnValue(false);
        }
    }
}
