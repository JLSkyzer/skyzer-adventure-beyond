package fr.eriniumgroup.skyzer.protection.guard;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Dernier conteneur de Domaine ouvert par chaque joueur : droit perdu, conteneur refermé aussitôt (critère 60). */
public final class OpenContainers {

    private static final Map<UUID, GlobalPos> OPEN = new HashMap<>();

    private OpenContainers() {}

    static void opened(ServerPlayer p, BlockPos pos) {
        OPEN.put(p.getUUID(), GlobalPos.of(p.level().dimension(), pos.immutable()));
    }

    /** À chaque changement de droits : exclusion, réglage, autorisation retirée, Domaine transféré. */
    public static void recheck(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            GlobalPos at = OPEN.get(p.getUUID());
            if (at == null || p.containerMenu == p.inventoryMenu) {
                continue;
            }
            ServerLevel level = server.getLevel(at.dimension());
            if (level != null && !TerrainGuard.allows(level, at.pos(), Actor.of(p), DomainAction.CONTAINER)) {
                p.closeContainer();
                OPEN.remove(p.getUUID());
            }
        }
    }

    static void forget(UUID player) {
        OPEN.remove(player);
    }

    static void clear() {
        OPEN.clear();
    }
}
