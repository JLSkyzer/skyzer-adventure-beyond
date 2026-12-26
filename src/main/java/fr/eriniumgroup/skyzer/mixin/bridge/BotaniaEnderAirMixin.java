package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Botania : la bouteille d'air de l'End change la pierre sur plusieurs blocs ; ceux du voisin restent. */
@Pseudo
@Mixin(targets = "vazkii.botania.common.entity.EnderAirBottleEntity", remap = false)
public abstract class BotaniaEnderAirMixin {

    @ModifyReturnValue(method = "getCoordsToPut", at = @At("RETURN"), remap = false)
    private List<BlockPos> skyzer$ownStone(List<BlockPos> spots) {
        Projectile self = (Projectile) (Object) this;
        Actor thrower = Actor.of(self);
        return spots.stream().filter(p -> TerrainGuard.allows(self.level(), p, thrower, DomainAction.BUILD)).toList();
    }
}
