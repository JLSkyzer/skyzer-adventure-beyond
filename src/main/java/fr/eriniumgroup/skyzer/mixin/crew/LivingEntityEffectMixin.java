package fr.eriniumgroup.skyzer.mixin.crew;

import fr.eriniumgroup.skyzer.crew.CrewCombat;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Potions néfastes entre membres d'un Équipage : aucun événement Forge annulable ne donne la source de l'effet. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityEffectMixin {

    @Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
    private void skyzer$crewEffects(MobEffectInstance effect, Entity source, CallbackInfoReturnable<Boolean> cir) {
        if (CrewCombat.blocksEffect((LivingEntity) (Object) this, effect, source)) {
            cir.setReturnValue(false);
        }
    }
}
