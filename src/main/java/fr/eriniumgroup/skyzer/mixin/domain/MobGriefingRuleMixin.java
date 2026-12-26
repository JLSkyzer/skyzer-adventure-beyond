package fr.eriniumgroup.skyzer.mixin.domain;

import fr.eriniumgroup.skyzer.protection.guard.GuardEvents;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Domaines : beaucoup de créatures de mods lisent la règle {@code mobGriefing} sans poster l'événement de Forge. */
@Mixin(GameRules.class)
public abstract class MobGriefingRuleMixin {

    @Inject(method = "getBoolean", at = @At("HEAD"), cancellable = true)
    private void skyzer$notHere(GameRules.Key<GameRules.BooleanValue> key, CallbackInfoReturnable<Boolean> cir) {
        if (key == GameRules.RULE_MOBGRIEFING && GuardEvents.mobStoppedHere()) {
            cir.setReturnValue(false);
        }
    }
}
