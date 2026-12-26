package fr.eriniumgroup.skyzer.mixin.bridge;

import com.simibubi.create.content.contraptions.actors.harvester.HarvesterMovementBehaviour;
import com.simibubi.create.content.contraptions.actors.plough.PloughMovementBehaviour;
import com.simibubi.create.content.contraptions.actors.roller.RollerMovementBehaviour;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.kinetics.base.BlockBreakingMovementBehaviour;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Create : foreuse, scie, moissonneuse, charrue et rouleau montés sur un engin. */
@Mixin(value = {BlockBreakingMovementBehaviour.class, HarvesterMovementBehaviour.class, PloughMovementBehaviour.class, RollerMovementBehaviour.class}, remap = false)
public abstract class CreateActorMixin {

    @Inject(method = {"visitNewPosition", "destroyBlock"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$passThrough(MovementContext context, BlockPos pos, CallbackInfo ci) {
        if (!ModBridge.contraption(context.contraption, context.world, pos, DomainAction.BUILD)) {
            ci.cancel();
        }
    }
}
