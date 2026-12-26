package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cyclic : les sceptres d'échange agissent par paquet, en zone. */
@Pseudo
@Mixin(targets = {
        "com.lothrazar.cyclic.item.builder.PacketSwapBlock",
        "com.lothrazar.cyclic.item.random.PacketRandomize"}, remap = false)
public abstract class CyclicSwapMixin {

    @Inject(method = "lambda$handle$0", at = @At("HEAD"), cancellable = true, remap = false)
    private static void skyzer$ownWall(@Coerce Object context, @Coerce Object packet, CallbackInfo ci) {
        if (!ModBridge.cyclicSwap(context, packet)) {
            ci.cancel();
        }
    }
}
