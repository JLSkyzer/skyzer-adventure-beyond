package fr.eriniumgroup.skyzer.mixin.adastra;

import earth.terrarium.adastra.api.planets.Planet;
import earth.terrarium.adastra.common.utils.ModUtils;
import fr.eriniumgroup.skyzer.space.Space;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import fr.eriniumgroup.skyzer.space.system.SpaceLandings;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Système Skyzer fermé tant que l'espace est coupé. On refuse ici, avant le voyage : annuler le changement de
 * dimension détruirait la fusée ({@code ModUtils.land} la remplace par un atterrisseur sans vérifier le résultat).
 */
@Mixin(value = ModUtils.class, remap = false)
public abstract class ModUtilsMixin {

    @Inject(method = "canTeleportToPlanet", at = @At("HEAD"), cancellable = true, require = 1)
    private static void skyzer$closed(Player player, Planet planet, CallbackInfoReturnable<Boolean> cir) {
        if (SkyzerDimensions.SKYZER_SYSTEM.equals(planet.solarSystem()) && !Space.active(player.level())
                && !player.hasPermissions(2)) {
            cir.setReturnValue(false);
        }
    }

    /** Seul passage d'Ad Astra vers un autre monde : l'atterrissage, et la chute depuis une orbite. */
    @Inject(method = "teleportToDimension", at = @At("RETURN"), require = 1)
    private static void skyzer$landed(Entity entity, ServerLevel level, CallbackInfoReturnable<Entity> cir) {
        if (entity instanceof ServerPlayer p) {
            SpaceLandings.get(p.server).landed(p.getUUID(), level.dimension());
        }
    }
}
