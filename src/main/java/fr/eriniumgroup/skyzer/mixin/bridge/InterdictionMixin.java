package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** MFFS : la matrice d'interdiction ne tue ni ne dépouille personne chez le voisin. */
@Pseudo
@Mixin(targets = {
        "dev.su5ed.mffs.util.module.AntiPersonnelModule",
        "dev.su5ed.mffs.util.module.BaseInterdictionModule",
        "dev.su5ed.mffs.util.module.ConfiscationModule"}, remap = false)
public abstract class InterdictionMixin {

    @Inject(method = "onDefend", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$peace(@Coerce Object matrix, LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (matrix instanceof BlockEntity be && TerrainGuard.crosses(target.level(), be.getBlockPos(), target.blockPosition())) {
            cir.setReturnValue(false);
        }
    }
}
