package fr.eriniumgroup.skyzer.contracts.board;

import fr.eriniumgroup.skyzer.contracts.ContractService;
import fr.eriniumgroup.skyzer.spawn.board.LeaderboardEntry;
import fr.eriniumgroup.skyzer.spawn.board.Leaderboards;
import net.minecraft.server.MinecraftServer;

import java.util.List;

/** Les deux classements des Contrats au Panthéon. */
public final class ContractLeaderboards {

    private ContractLeaderboards() {}

    public static void register() {
        Leaderboards.register("contracts_week", (server, n) -> top(server, true, n));
        Leaderboards.register("contracts_total", (server, n) -> top(server, false, n));
    }

    private static List<LeaderboardEntry> top(MinecraftServer server, boolean week, int n) {
        return ContractService.get(server).scores(week, n).stream()
                .map(s -> new LeaderboardEntry(s.player(), s.name(), s.value())).toList();
    }
}
