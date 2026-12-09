package fr.eriniumgroup.skyzer.spawn.board;

import java.util.UUID;

/** Une ligne de classement ; {@code value} dépend du {@link Leaderboards.ValueFormat} du classement. */
public record LeaderboardEntry(UUID player, String name, long value) {}
