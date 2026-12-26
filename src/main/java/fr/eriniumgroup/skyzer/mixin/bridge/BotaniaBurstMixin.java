package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vazkii.botania.common.entity.ManaBurstEntity;

/** Botania : une salve de mana venue d'ailleurs s'éteint contre les blocs du voisin (lentilles de perçage, de feu, de peinture...). */
@Mixin(value = ManaBurstEntity.class, remap = false)
public abstract class BotaniaBurstMixin {

    @Inject(method = {"onHitBlock", "m_8060_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$fizzle(BlockHitResult hit, CallbackInfo ci) {
        ManaBurstEntity self = (ManaBurstEntity) (Object) this;
        if (!ModBridge.burst(self, self.getBurstSourceBlockPos(), hit.getBlockPos())) {
            if (!self.isFake()) {
                self.discard();
            }
            ci.cancel();
        }
    }
}
