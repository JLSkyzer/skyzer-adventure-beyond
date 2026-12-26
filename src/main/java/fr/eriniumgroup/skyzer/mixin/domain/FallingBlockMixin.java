package fr.eriniumgroup.skyzer.mixin.domain;

import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.world.entity.item.FallingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Domaines : un bloc projeté depuis l'extérieur ne se pose pas chez le voisin ; il retombe en objet. Priorité basse = notre
 *  garde parle la première : InsaneLib remplace toute la chute. */
@Mixin(value = FallingBlockEntity.class, priority = 500)
public abstract class FallingBlockMixin {

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void skyzer$stopAtBorder(CallbackInfo ci) {
        FallingBlockEntity self = (FallingBlockEntity) (Object) this;
        if (TerrainGuard.crosses(self.level(), self.getStartPos(), self.blockPosition())) {
            if (self.dropItem) {
                self.spawnAtLocation(self.getBlockState().getBlock());
            }
            self.discard();
            ci.cancel();
        }
    }
}
