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
        int index = policy == MissPolicy.RESET ? 0 : Math.max(0, (last / tierLength) * tierLength - tierLength);
        return new ClaimPlan(ClaimOutcome.OK, index, true);
    }
}
