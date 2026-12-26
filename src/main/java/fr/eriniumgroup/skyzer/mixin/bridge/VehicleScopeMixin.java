package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import fr.eriniumgroup.skyzer.protection.guard.MachineScope;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Immersive Vehicles : retient quel véhicule agit, pour savoir qui le conduit. */
@Pseudo
@Mixin(targets = {
        "minecrafttransportsimulator.entities.instances.APart",
        "minecrafttransportsimulator.entities.instances.EntityBullet",
        "minecrafttransportsimulator.entities.instances.EntityVehicleF_Physics"}, remap = false)
public abstract class VehicleScopeMixin {

    @WrapMethod(method = "update()V", remap = false)
    private void skyzer$remember(Operation<Void> original) {
        Object before = MachineScope.announce(this);
        try {
            original.call();
        } finally {
            MachineScope.announce(before);
        }
    }
}
