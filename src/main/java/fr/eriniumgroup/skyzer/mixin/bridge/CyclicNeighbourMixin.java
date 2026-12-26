package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cyclic : casseur et poseurs n'agissent pas sur le bloc d'en face s'il est au voisin. */
@Pseudo
@Mixin(targets = {
        "com.lothrazar.cyclic.block.breaker.TileBreaker",
        "com.lothrazar.cyclic.block.placer.TilePlacer",
        "com.lothrazar.cyclic.block.placerfluid.TilePlacerFluid"}, remap = false)
public abstract class CyclicNeighbourMixin {

    @Inject(method = "tick()V", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$stayHome(CallbackInfo ci) {
        if (ModBridge.facesAbroad((BlockEntity) (Object) this)) {
            ci.cancel();
        }
    }
}
