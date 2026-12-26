package fr.eriniumgroup.skyzer.mixin.bridge;

import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.logistics.depot.EjectorBlockEntity;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Create : l'éjecteur ne range pas ses objets dans un conteneur du voisin. */
@Mixin(value = EjectorBlockEntity.class, remap = false)
public abstract class CreateEjectorMixin {

    @Shadow(remap = false)
    public abstract BlockPos getTargetPosition();

    @Inject(method = "getTargetOpenInv", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$noDelivery(CallbackInfoReturnable<DirectBeltInputBehaviour> cir) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (self.getLevel() != null && !TerrainGuard.machine(self.getLevel(), self.getBlockPos(), getTargetPosition(), DomainAction.CONTAINER, "create")) {
            cir.setReturnValue(null);
        }
    }
}
