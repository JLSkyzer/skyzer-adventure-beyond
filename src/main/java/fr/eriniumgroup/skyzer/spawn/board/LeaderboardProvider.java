package fr.eriniumgroup.skyzer.spawn.board;

import net.minecraft.server.MinecraftServer;

import java.util.List;

/** Source d'un classement : les {@code n} premiers, du meilleur au moins bon. */
@FunctionalInterface
public interface LeaderboardProvider {
    List<LeaderboardEntry> top(MinecraftServer server, int n);
}
