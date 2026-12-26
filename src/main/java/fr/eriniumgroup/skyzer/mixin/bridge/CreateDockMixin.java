package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.contraptions.actors.psi.PortableStorageInterfaceBlockEntity;
import com.simibubi.create.content.contraptions.actors.psi.PortableStorageInterfaceMovement;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Create : un train ne vide pas les stocks d'un Domaine qu'il traverse. */
@Mixin(value = PortableStorageInterfaceMovement.class, remap = false)
public abstract class CreateDockMixin {

    @ModifyExpressionValue(method = "findInterface", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/contraptions/actors/psi/PortableStorageInterfaceMovement;findStationaryInterface(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;)Lcom/simibubi/create/content/contraptions/actors/psi/PortableStorageInterfaceBlockEntity;", remap = false), remap = false)
    private PortableStorageInterfaceBlockEntity skyzer$closedDock(PortableStorageInterfaceBlockEntity dock, @Local(argsOnly = true) MovementContext context) {
        return dock == null || ModBridge.contraption(context.contraption, context.world, dock.getBlockPos(), DomainAction.CONTAINER) ? dock : null;
    }
}
