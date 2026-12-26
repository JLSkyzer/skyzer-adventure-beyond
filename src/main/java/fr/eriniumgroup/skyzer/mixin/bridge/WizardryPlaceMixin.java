package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Wizardry : un sort ne pose pas de bloc chez le voisin. */
@Pseudo
@Mixin(targets = "com.binaris.wizardry.api.content.util.BlockUtil", remap = false)
public abstract class WizardryPlaceMixin {

    @Inject(method = "canPlaceBlock", at = @At("HEAD"), cancellable = true, remap = false)
    private static void skyzer$ownGround(LivingEntity caster, Level level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!TerrainGuard.allows(level, pos, Actor.of(caster), DomainAction.BUILD)) {
            cir.setReturnValue(false);
        }
    }
}
