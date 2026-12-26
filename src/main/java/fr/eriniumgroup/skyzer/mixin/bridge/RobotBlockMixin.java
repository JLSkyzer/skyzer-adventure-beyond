package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** OC2R : un robot ne casse ni ne pose chez le voisin. */
@Pseudo
@Mixin(targets = "li.cil.oc2.common.bus.device.rpc.item.BlockOperationsModuleDevice", remap = false)
public abstract class RobotBlockMixin {

    @Shadow(remap = false)
    @Final
    private Entity entity;

    @Inject(method = "tryHarvestBlock", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$noBreak(ServerLevel level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!TerrainGuard.allows(level, pos, Actor.of(entity), DomainAction.BUILD)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "place(Lli/cil/oc2/api/util/RobotOperationSide;)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$noPlace(@Coerce Object side, CallbackInfoReturnable<Boolean> cir) {
        if (!ModBridge.around(entity, DomainAction.BUILD)) {
            cir.setReturnValue(false);
        }
    }
}
