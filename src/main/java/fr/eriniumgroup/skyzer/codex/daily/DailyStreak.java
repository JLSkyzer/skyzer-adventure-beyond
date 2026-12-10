package fr.eriniumgroup.skyzer.codex.daily;

/** La série de connexion, sans Minecraft. */
public final class DailyStreak {

    private DailyStreak() {}

    public static ClaimPlan plan(StreakState s, long today, int cycle, MissPolicy policy, int tierLength) {
        if (s.equals(StreakState.NONE)) {
            return new ClaimPlan(ClaimOutcome.OK, 0, false);
        }
        int last = Math.floorMod(s.lastIndex(), cycle);
        if (today == s.lastClaimDay()) {
            return new ClaimPlan(ClaimOutcome.ALREADY_CLAIMED, last, false);
        }
        if (today < s.lastClaimDay()) {
            return new ClaimPlan(ClaimOutcome.CLOCK_BACK, last, false);
        }
        if (today == s.lastClaimDay() + 1) {
            return new ClaimPlan(ClaimOutcome.OK, (last + 1) % cycle, false);
        }
        // cycle terminé : le jour suivant était le premier, reculer d'un palier rapporterait plus que d'être assidu
        int index = policy == MissPolicy.RESET || last == cycle - 1 ? 0
                : Math.max(0, (last / tierLength) * tierLength - tierLength);
        return new ClaimPlan(ClaimOutcome.OK, index, true);
    }

    /**
     * Verrou posé à la réclamation : changer l'heure ou le fuseau du changement de jour n'ouvre pas une seconde
     * réclamation avant l'instant qui était prévu ({@code lockedUntil}, millisecondes ; 0 : aucun).
     */
    public static ClaimPlan locked(ClaimPlan plan, StreakState s, int cycle, long now, long lockedUntil) {
        if (plan.outcome() != ClaimOutcome.OK || now >= lockedUntil) {
            return plan;
        }
        return new ClaimPlan(ClaimOutcome.ALREADY_CLAIMED, Math.floorMod(s.lastIndex(), cycle), false);
    }
}
