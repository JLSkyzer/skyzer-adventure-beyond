package fr.eriniumgroup.skyzer.codex.daily;

/** Ce que donnerait une réclamation aujourd'hui. */
public record ClaimPlan(ClaimOutcome outcome, int index, boolean streakBroken) {
}
