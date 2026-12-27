package fr.eriniumgroup.skyzer.mixin.client;

import fr.eriniumgroup.skyzer.client.warehouse.WarehouseVolumes;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Curseurs de l'Entrepôt : un seul passage obligé, quel que soit celui qui joue le son (robot, bloc posé, serveur). */
@Mixin(AbstractSoundInstance.class)
public abstract class SoundVolumeMixin {

    @Inject(method = "getVolume", at = @At("RETURN"), cancellable = true)
    private void skyzer$warehouseVolume(CallbackInfoReturnable<Float> cir) {
        float part = WarehouseVolumes.of(((SoundInstance) this).getLocation());
        if (part != 1) {
            cir.setReturnValue(cir.getReturnValueF() * part);
        }
    }
}
