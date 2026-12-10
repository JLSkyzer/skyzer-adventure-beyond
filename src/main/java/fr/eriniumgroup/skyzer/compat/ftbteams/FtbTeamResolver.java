package fr.eriniumgroup.skyzer.compat.ftbteams;

import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import fr.eriniumgroup.skyzer.chronicles.team.TeamResolver;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Progression par équipe FTB Teams ; tant que son gestionnaire n'est pas prêt, par joueur. */
public final class FtbTeamResolver implements TeamResolver {

    private FtbTeamResolver() {}

    public static TeamResolver create() {
        return new FtbTeamResolver();
    }

    private static boolean ready() {
        return FTBTeamsAPI.api().isManagerLoaded();
    }

    @Override
    public UUID teamOf(UUID player) {
        if (!ready()) {
            return player;
        }
        return FTBTeamsAPI.api().getManager().getTeamForPlayerID(player).map(Team::getId).orElse(player);
    }

    @Override
    public Set<UUID> members(UUID teamKey) {
        if (ready()) {
            Optional<Team> team = FTBTeamsAPI.api().getManager().getTeamByID(teamKey);
            if (team.isPresent() && !team.get().getMembers().isEmpty()) {
                return new LinkedHashSet<>(team.get().getMembers());
            }
        }
        return Set.of(teamKey);
    }

    @Override
    public Collection<ServerPlayer> onlineMembers(MinecraftServer server, UUID teamKey) {
        List<ServerPlayer> out = new java.util.ArrayList<>();
        for (UUID member : members(teamKey)) {
            ServerPlayer p = server.getPlayerList().getPlayer(member);
            if (p != null) {
                out.add(p);
            }
        }
        return out;
    }
}
