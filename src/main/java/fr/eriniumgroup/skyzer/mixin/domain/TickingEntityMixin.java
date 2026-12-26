package fr.eriniumgroup.skyzer.mixin.domain;

import fr.eriniumgroup.skyzer.protection.guard.MachineScope;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Domaines : même chose pour une entité. Un passager agit à son tour, pendant celui de sa monture. */
@Mixin(ServerLevel.class)
public abstract class TickingEntityMixin {

    @Inject(method = "tickNonPassenger", at = @At("HEAD"))
    private void skyzer$enter(Entity entity, CallbackInfo ci) {
        MachineScope.entity(entity);
    }

    @Inject(method = "tickNonPassenger", at = @At("RETURN"))
    private void skyzer$leave(Entity entity, CallbackInfo ci) {
        MachineScope.entity(null);
    }

    @Inject(method = "tickPassenger", at = @At("HEAD"))
    private void skyzer$enterPassenger(Entity mount, Entity passenger, CallbackInfo ci) {
        MachineScope.entity(passenger);
    }
}
