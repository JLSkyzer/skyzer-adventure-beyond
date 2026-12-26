package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Immersive Engineering et Petroleum : lance-produits, fusée éclairante, cocktail. */
@Pseudo
@Mixin(targets = {
        "blusunrize.immersiveengineering.common.entities.ChemthrowerShotEntity",
        "blusunrize.immersiveengineering.common.entities.RevolvershotFlareEntity",
        "flaxbeard.immersivepetroleum.common.entity.MolotovItemEntity"}, remap = false)
public abstract class ForeignShotMixin {

    @Inject(method = "m_6532_", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$inert(HitResult hit, CallbackInfo ci) {
        if (ModBridge.stopped((Projectile) (Object) this, hit)) {
            ci.cancel();
        }
    }
}
