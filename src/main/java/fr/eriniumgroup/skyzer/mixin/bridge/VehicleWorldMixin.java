package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import java.util.List;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Immersive Vehicles : casse, feu et travaux des champs passent tous par ici. */
@Pseudo
@Mixin(targets = "mcinterface1201.WrapperWorld", remap = false)
public abstract class VehicleWorldMixin {

    @Shadow(remap = false)
    @Final
    protected Level world;

    @Inject(method = {"destroyBlock", "destroyBlockQuietly"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$noCrash(@Coerce Object at, boolean flag, CallbackInfo ci) {
        if (!ModBridge.vehicle(world, at)) {
            ci.cancel();
        }
    }

    @Inject(method = "setToFire", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$noFire(@Coerce Object at, @Coerce Object side, CallbackInfo ci) {
        if (!ModBridge.vehicle(world, at)) {
            ci.cancel();
        }
    }

    @Inject(method = {"harvestBlock"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$noHarvest(@Coerce Object at, List<?> drops, CallbackInfoReturnable<Boolean> cir) {
        if (!ModBridge.vehicle(world, at)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = {"plantBlock", "fertilizeBlock"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$noPlanting(@Coerce Object at, @Coerce Object stack, CallbackInfoReturnable<Boolean> cir) {
        if (!ModBridge.vehicle(world, at)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "plowBlock", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$noPlow(@Coerce Object at, CallbackInfoReturnable<Boolean> cir) {
        if (!ModBridge.vehicle(world, at)) {
            cir.setReturnValue(false);
        }
    }
}
