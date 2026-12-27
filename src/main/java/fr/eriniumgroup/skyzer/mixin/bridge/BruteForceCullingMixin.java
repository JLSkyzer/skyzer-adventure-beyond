package fr.eriniumgroup.skyzer.mixin.bridge;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Brute Force Rendering Culling cache par erreur des blocs bien visibles quand la caméra se pose à certains endroits : le contenu de tous les
 * racks d'un chunk disparaît d'un coup et revient au premier mouvement. Nos blocs animés échappent à son tri ; la distance d'affichage et
 * EntityCulling, qui les jugent bien, suffisent.
 */
@Pseudo
@Mixin(targets = "rogo.renderingculling.api.CullingStateManager", remap = false)
public abstract class BruteForceCullingMixin {

    @Inject(method = "shouldSkipBlockEntity", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void skyzer$keepOurs(BlockEntity be, AABB box, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (be.getClass().getName().startsWith("fr.eriniumgroup.skyzer.")) {
            cir.setReturnValue(false);
        }
    }
}
