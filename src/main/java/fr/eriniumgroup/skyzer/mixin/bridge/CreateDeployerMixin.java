package fr.eriniumgroup.skyzer.mixin.bridge;

import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import com.simibubi.create.content.kinetics.deployer.DeployerMovementBehaviour;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Create : le déployeur d'un engin. Son poseur connu décide ; sinon, le lieu où l'engin a été assemblé. */
@Mixin(value = DeployerMovementBehaviour.class, remap = false)
public abstract class CreateDeployerMixin {

    @Inject(method = "activate", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$passThrough(MovementContext context, BlockPos pos, DeployerFakePlayer player, @Coerce Object mode, CallbackInfo ci) {
        if (Actor.of(player).id() == null && !ModBridge.contraption(context.contraption, context.world, pos, DomainAction.BUILD)) {
            ci.cancel();
        }
    }

    @Inject(method = "activateAsSchematicPrinter", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$printAtHome(MovementContext context, BlockPos pos, DeployerFakePlayer player, Level level, ItemStack filter, CallbackInfo ci) {
        if (Actor.of(player).id() == null && !ModBridge.contraption(context.contraption, context.world, pos, DomainAction.BUILD)) {
            ci.cancel();
        }
    }
}
