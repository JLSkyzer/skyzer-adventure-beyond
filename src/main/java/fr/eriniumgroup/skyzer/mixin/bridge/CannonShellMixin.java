package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Create Big Cannons : un boulet ne perce pas les murs du voisin. */
@Pseudo
@Mixin(targets = "rbasamoyai.createbigcannons.munitions.big_cannon.AbstractBigCannonProjectile", remap = false)
public abstract class CannonShellMixin {

    @WrapOperation(method = "calculateBlockPenetration", at = @At(value = "INVOKE", target = "Lrbasamoyai/createbigcannons/munitions/ProjectileContext;griefState()Lrbasamoyai/createbigcannons/config/CBCCfgMunitions$GriefState;", remap = false), remap = false)
    private @Coerce Object skyzer$noBreach(@Coerce Object context, Operation<Object> original, @Local(argsOnly = true) BlockHitResult hit) {
        Entity self = (Entity) (Object) this;
        return TerrainGuard.allows(self.level(), hit.getBlockPos(), Actor.of(self), DomainAction.BUILD) ? original.call(context)
                : ModBridge.constant("rbasamoyai.createbigcannons.config.CBCCfgMunitions$GriefState", "NO_DAMAGE");
    }
}
