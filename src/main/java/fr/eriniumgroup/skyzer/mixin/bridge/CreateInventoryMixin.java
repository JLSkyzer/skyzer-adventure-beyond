package fr.eriniumgroup.skyzer.mixin.bridge;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.CapManipulationBehaviourBase;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.createmod.catnip.math.BlockFace;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.util.LazyOptional;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Create : entonnoir et empaqueteur ne servent pas un conteneur du voisin. */
@Mixin(value = CapManipulationBehaviourBase.class, remap = false)
public abstract class CreateInventoryMixin {

    @Shadow(remap = false)
    protected LazyOptional<?> targetCapability;

    @Shadow(remap = false)
    public abstract BlockFace getTarget();

    @Inject(method = {"findNewCapability", "lazyTick"}, at = @At("RETURN"), remap = false)
    private void skyzer$ownStock(CallbackInfo ci) {
        BlockEntity self = ((BlockEntityBehaviour) (Object) this).blockEntity;
        if (targetCapability.isPresent() && self.getLevel() != null
                && !TerrainGuard.machine(self.getLevel(), self.getBlockPos(), getTarget().getOpposite().getPos(), DomainAction.CONTAINER, "create")) {
            targetCapability = LazyOptional.empty();
        }
    }
}
