package fr.eriniumgroup.skyzer.world.guardian;

import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.spawn.board.LeaderboardEntry;
import fr.eriniumgroup.skyzer.spawn.board.Leaderboards;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaRegistry;
import net.minecraft.server.MinecraftServer;

import java.util.List;

/** Classements du Panthéon {@code guardian_<ordre>} : premiers vainqueurs, la valeur est la date de la victoire. */
public final class GuardianBoards {

    private GuardianBoards() {}

    public static void register() {
        for (SkyzerOrder order : SkyzerOrder.values()) {
            Leaderboards.register("guardian_" + order.id(), (server, n) -> top(server, order, n),
                    Leaderboards.ValueFormat.DATE);
        }
    }

    public static List<LeaderboardEntry> top(MinecraftServer server, SkyzerOrder order, int n) {
        return ArenaRegistry.get(server).firstVictories(order).stream().limit(Math.max(0, n))
                .map(v -> new LeaderboardEntry(v.player(), v.name(), v.epochMillis())).toList();
    }
}
