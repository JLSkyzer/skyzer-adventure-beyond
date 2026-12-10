package fr.eriniumgroup.skyzer.space.city.boss;

import fr.eriniumgroup.skyzer.space.city.quarter.QuarterProgress;
import fr.eriniumgroup.skyzer.spawn.board.LeaderboardEntry;
import fr.eriniumgroup.skyzer.spawn.board.LeaderboardProvider;
import net.minecraft.server.MinecraftServer;

import java.util.List;
import java.util.UUID;

/** « Qui a fini le jeu en premier » : date de la première défaite de l'Écho, les premiers en tête. */
public final class FinalBossLeaderboard implements LeaderboardProvider {

    @Override
    public List<LeaderboardEntry> top(MinecraftServer server, int n) {
        return QuarterProgress.get(server).bossWinners(n).stream()
                .map(e -> new LeaderboardEntry(e.getKey(), name(server, e.getKey()), e.getValue())).toList();
    }

    private static String name(MinecraftServer server, UUID id) {
        var cache = server.getProfileCache();
        return cache == null ? id.toString().substring(0, 8)
                : cache.get(id).map(com.mojang.authlib.GameProfile::getName).orElse(id.toString().substring(0, 8));
    }
}
