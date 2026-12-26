package fr.eriniumgroup.skyzer.mixin.bridge;

import com.simibubi.create.content.fluids.transfer.FluidManipulationBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Create : la poulie à tuyau vide ou remplit un bassin, qui s'arrête à la frontière. */
@Mixin(value = FluidManipulationBehaviour.class, remap = false)
public abstract class CreateFluidAreaMixin {

    @ModifyVariable(method = "search", at = @At("HEAD"), argsOnly = true, remap = false)
    private BiConsumer<BlockPos, Integer> skyzer$ownWater(BiConsumer<BlockPos, Integer> add) {
        BlockEntity self = ((BlockEntityBehaviour) (Object) this).blockEntity;
        return (pos, distance) -> {
            if (TerrainGuard.machine(self.getLevel(), self.getBlockPos(), pos, DomainAction.BUILD, "create")) {
                add.accept(pos, distance);
            }
        };
    }
}
