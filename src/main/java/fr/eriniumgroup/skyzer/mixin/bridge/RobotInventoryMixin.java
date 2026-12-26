package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** OC2R : un robot ne vide pas les coffres du voisin. */
@Pseudo
@Mixin(targets = "li.cil.oc2.common.bus.device.rpc.item.InventoryOperationsModuleDevice", remap = false)
public abstract class RobotInventoryMixin {

    @Shadow(remap = false)
    @Final
    private Entity entity;

    @Inject(method = "getItemStackHandlersAt", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$ownStock(BlockPos pos, Direction side, CallbackInfoReturnable<Stream<?>> cir) {
        if (!TerrainGuard.allows(entity.level(), pos, Actor.of(entity), DomainAction.CONTAINER)) {
            cir.setReturnValue(Stream.empty());
        }
    }
}
