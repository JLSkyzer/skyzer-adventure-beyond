package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Modular Routers : un routeur n'atteint pas les blocs du voisin, même depuis une autre dimension. */
@Pseudo
@Mixin(targets = {
        "me.desht.modularrouters.logic.compiled.CompiledSenderModule1",
        "me.desht.modularrouters.logic.compiled.CompiledSenderModule2",
        "me.desht.modularrouters.logic.compiled.CompiledSenderModule3",
        "me.desht.modularrouters.logic.compiled.CompiledPullerModule1",
        "me.desht.modularrouters.logic.compiled.CompiledPullerModule2",
        "me.desht.modularrouters.logic.compiled.CompiledFluidModule1",
        "me.desht.modularrouters.logic.compiled.CompiledFluidModule2",
        "me.desht.modularrouters.logic.compiled.CompiledDistributorModule",
        "me.desht.modularrouters.logic.compiled.CompiledEnergyDistributorModule",
        "me.desht.modularrouters.logic.compiled.CompiledEnergyOutputModule"}, remap = false)
public abstract class ModularRouterMixin {

    @Inject(method = "execute", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$shortReach(@Coerce BlockEntity router, CallbackInfoReturnable<Boolean> cir) {
        if (!ModBridge.routerTargets(this, router)) {
            cir.setReturnValue(false);
        }
    }
}
