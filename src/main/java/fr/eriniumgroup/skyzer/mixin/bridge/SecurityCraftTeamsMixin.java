package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.crew.CrewBridge;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;

/**
 * Les blocs SecurityCraft d'un membre sont ceux de son Équipage. Posé sur l'aiguillage plutôt que dans la liste des équipes
 * du mod : il la réécrit à chaque lecture de sa configuration, et l'ignore si son option d'équipe est coupée (cas du pack).
 */
@Pseudo
@Mixin(targets = "net.geforcemods.securitycraft.util.TeamUtils", remap = false)
public abstract class SecurityCraftTeamsMixin {

    @Inject(method = "areOnSameTeam", at = @At("HEAD"), cancellable = true, remap = false)
    private static void skyzer$crew(@Coerce Object a, @Coerce Object b, CallbackInfoReturnable<Boolean> cir) {
        if (a instanceof SecurityCraftOwnerAccessor x && b instanceof SecurityCraftOwnerAccessor y
                && CrewBridge.sameCrew(x.skyzer$uuid(), y.skyzer$uuid())) {
            cir.setReturnValue(true);
        }
    }

    /** Alertes : tous les membres en ligne. */
    @Inject(method = "getOnlinePlayersFromOwner", at = @At("RETURN"), cancellable = true, remap = false)
    private static void skyzer$alert(MinecraftServer server, @Coerce Object owner, CallbackInfoReturnable<Collection<ServerPlayer>> cir) {
        if (owner instanceof SecurityCraftOwnerAccessor o) {
            Collection<ServerPlayer> crew = CrewBridge.online(server, o.skyzer$uuid());
            if (!crew.isEmpty()) {
                cir.setReturnValue(crew);
            }
        }
    }
}
