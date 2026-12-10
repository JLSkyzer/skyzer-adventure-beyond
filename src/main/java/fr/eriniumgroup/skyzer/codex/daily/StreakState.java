package fr.eriniumgroup.skyzer.codex.daily;

/** Dernier jour réclamé ({@code epochDay} du jour de jeu) et son rang dans le cycle. */
public record StreakState(long lastClaimDay, int lastIndex) {

    public static final StreakState NONE = new StreakState(-1, -1);
}
