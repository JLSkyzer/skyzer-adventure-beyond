package fr.eriniumgroup.skyzer.mixin.bridge;

import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.domain.DomainIndex;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import java.util.List;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Create : un bras mécanique ne prend ni ne dépose rien chez le voisin. */
@Mixin(value = ArmBlockEntity.class, remap = false)
public abstract class CreateArmMixin {

    @Shadow(remap = false)
    List<ArmInteractionPoint> inputs;
    @Shadow(remap = false)
    List<ArmInteractionPoint> outputs;

    @Inject(method = "initInteractionPoints", at = @At("RETURN"), remap = false)
    private void skyzer$shortReach(CallbackInfo ci) {
        BlockEntity self = (BlockEntity) (Object) this;
        Level level = self.getLevel();
        // un Domaine peut être créé après la pose du bras : on relit donc ses cibles une fois par seconde
        if (level == null || level.isClientSide || DomainIndex.isEmpty() || level.getGameTime() % 20 != 0) {
            return;
        }
        inputs.removeIf(p -> !TerrainGuard.machine(level, self.getBlockPos(), p.getPos(), DomainAction.CONTAINER, "create"));
        outputs.removeIf(p -> !TerrainGuard.machine(level, self.getBlockPos(), p.getPos(), DomainAction.CONTAINER, "create"));
    }
}
