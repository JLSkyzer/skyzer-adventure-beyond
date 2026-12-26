package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Supplementaries : une brique lancée ne casse pas les vitres du voisin. */
@Pseudo
@Mixin(targets = "net.mehvahdjukaar.supplementaries.common.entities.ThrowableBrickEntity", remap = false)
public abstract class BrickMixin {

    @Inject(method = "breakGlass", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$ownWindow(BlockPos pos, int chance, Player thrower, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!TerrainGuard.allows(self.level(), pos, Actor.of(self), DomainAction.BUILD)) {
            ci.cancel();
        }
    }
}
