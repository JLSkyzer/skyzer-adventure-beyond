package fr.eriniumgroup.skyzer.chronicles.team;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Sans FTB Teams : un joueur seul est sa propre équipe. */
public final class SoloTeamResolver implements TeamResolver {

    @Override
    public UUID teamOf(UUID player) {
        return player;
    }

    @Override
    public Set<UUID> members(UUID teamKey) {
        return Set.of(teamKey);
    }

    @Override
    public Collection<ServerPlayer> onlineMembers(MinecraftServer server, UUID teamKey) {
        ServerPlayer p = server.getPlayerList().getPlayer(teamKey);
        return p == null ? List.of() : List.of(p);
    }
}
