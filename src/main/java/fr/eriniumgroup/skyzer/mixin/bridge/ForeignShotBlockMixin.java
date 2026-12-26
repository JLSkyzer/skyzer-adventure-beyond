package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Projectiles de plusieurs mods qui agissent sur le bloc touché, sans aucun événement : ils disparaissent chez le voisin. */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.equipment.potatoCannon.PotatoProjectileEntity",
        "com.jesz.createdieselgenerators.content.tools.ChemicalSprayerProjectileEntity",
        "electrodynamics.common.entity.projectile.types.EntityMetalRod",
        "mekanism.common.entity.EntityFlame",
        "net.mehvahdjukaar.supplementaries.common.entities.RopeArrowEntity",
        "net.mehvahdjukaar.supplementaries.common.entities.SlingshotProjectileEntity",
        "org.violetmoon.quark.content.tools.entity.TorchArrow",
        "vazkii.botania.common.entity.VineBallEntity"}, remap = false)
public abstract class ForeignShotBlockMixin {

    @Inject(method = {"m_8060_", "onHitBlock"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$inert(BlockHitResult hit, CallbackInfo ci) {
        if (ModBridge.stopped((Projectile) (Object) this, hit)) {
            ci.cancel();
        }
    }
}
