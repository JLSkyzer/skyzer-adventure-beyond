package fr.eriniumgroup.skyzer.crew;

import fr.eriniumgroup.skyzer.chronicles.team.TeamResolver;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** L'Équipage partage la progression des Chroniques ; un joueur seul est sa propre équipe. */
public final class CrewTeamResolver implements TeamResolver {

    @Override
    public UUID teamOf(UUID player) {
        UUID crew = CrewIndex.crewOf(player);
        return crew == null ? player : crew;
    }

    @Override
    public Set<UUID> members(UUID teamKey) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        Crew crew = server == null ? null : CrewService.get(server).byId(teamKey).orElse(null);
        if (crew == null) {
            return Set.of(teamKey);
        }
        Set<UUID> ids = new LinkedHashSet<>();
        crew.members().forEach(m -> ids.add(m.id()));
        return ids;
    }

    @Override
    public Collection<ServerPlayer> onlineMembers(MinecraftServer server, UUID teamKey) {
        return members(teamKey).stream().map(server.getPlayerList()::getPlayer).filter(java.util.Objects::nonNull).toList();
    }
}
