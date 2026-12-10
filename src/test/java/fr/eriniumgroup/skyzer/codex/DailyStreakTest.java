package fr.eriniumgroup.skyzer.codex;

import fr.eriniumgroup.skyzer.codex.daily.ClaimOutcome;
import fr.eriniumgroup.skyzer.codex.daily.ClaimPlan;
import fr.eriniumgroup.skyzer.codex.daily.DailyStreak;
import fr.eriniumgroup.skyzer.codex.daily.MissPolicy;
import fr.eriniumgroup.skyzer.codex.daily.StreakState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DailyStreakTest {

    private static ClaimPlan plan(StreakState s, long today) {
        return DailyStreak.plan(s, today, 28, MissPolicy.STEP_BACK, 7);
    }

    @Test
    void premierJour() {
        assertEquals(0, plan(StreakState.NONE, 100).index());
    }

    @Test
    void jourSuivant() {
        assertEquals(5, plan(new StreakState(99, 4), 100).index());
    }

    @Test
    void finDeCycleRevientAuDebut() {
        assertEquals(0, plan(new StreakState(99, 27), 100).index());
    }

    @Test
    void dejaReclame() {
        assertEquals(ClaimOutcome.ALREADY_CLAIMED, plan(new StreakState(100, 3), 100).outcome());
    }

    @Test
    void clockBackIsRefused() {
        assertEquals(ClaimOutcome.CLOCK_BACK, plan(new StreakState(101, 3), 100).outcome());
    }

    @Test
    void manqueRetourAuDebut() {
        assertEquals(0, DailyStreak.plan(new StreakState(97, 20), 100, 28, MissPolicy.RESET, 7).index());
    }

    @Test
    void manqueReculDUnPalier() {
        ClaimPlan p = plan(new StreakState(97, 16), 100);
        assertEquals(7, p.index());
        assertTrue(p.streakBroken());
    }

    @Test
    void reculDepuisLePremierPalier() {
        assertEquals(0, plan(new StreakState(97, 3), 100).index());
    }

    @Test
    void jourManqueApresLeDernierJourRevientAuDebut() {
        assertEquals(0, plan(new StreakState(97, 27), 100).index());
    }

    @Test
    void verrouJusquAuChangementDeJourPrevu() {
        StreakState s = new StreakState(99, 4);
        ClaimPlan ok = plan(s, 100);
        assertEquals(ClaimOutcome.ALREADY_CLAIMED, DailyStreak.locked(ok, s, 28, 999, 1_000).outcome());
        assertEquals(ClaimOutcome.OK, DailyStreak.locked(ok, s, 28, 1_000, 1_000).outcome());
        ClaimPlan back = plan(new StreakState(101, 4), 100);
        assertEquals(ClaimOutcome.CLOCK_BACK, DailyStreak.locked(back, s, 28, 999, 1_000).outcome());
    }

    @Test
    void cycleDeSept() {
        assertEquals(0, DailyStreak.plan(new StreakState(99, 6), 100, 7, MissPolicy.RESET, 7).index());
    }
}
