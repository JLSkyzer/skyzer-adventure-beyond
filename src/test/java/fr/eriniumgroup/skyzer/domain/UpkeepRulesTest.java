package fr.eriniumgroup.skyzer.domain;

import org.junit.jupiter.api.Test;

import static fr.eriniumgroup.skyzer.domain.UpkeepRules.DAY;
import static fr.eriniumgroup.skyzer.domain.UpkeepRules.WEEK;
import static org.junit.jupiter.api.Assertions.assertEquals;

class UpkeepRulesTest {

    @Test
    void lesEtapesSeSuiventDansLOrdre() {
        long due = 100 * DAY;
        assertEquals(UpkeepRules.Stage.PAID, UpkeepRules.stage(due - 1, due));
        assertEquals(UpkeepRules.Stage.WARNED, UpkeepRules.stage(due, due));
        assertEquals(UpkeepRules.Stage.WARNED, UpkeepRules.stage(due + 7 * DAY - 1, due));
        assertEquals(UpkeepRules.Stage.SUSPENDED, UpkeepRules.stage(due + 7 * DAY, due));
        assertEquals(UpkeepRules.Stage.SUSPENDED, UpkeepRules.stage(due + 21 * DAY - 1, due));
        assertEquals(UpkeepRules.Stage.SHRINKING, UpkeepRules.stage(due + 21 * DAY, due));
    }

    @Test
    void leNoyauEstGratuit() {
        assertEquals(0, UpkeepRules.weekly(0, 500));
        assertEquals(2_500, UpkeepRules.weekly(5, 500));
    }

    /** Payer treize semaines pour un chunk puis en acheter dix ne donne pas treize semaines pour onze. */
    @Test
    void lAvanceGardeSaValeur() {
        assertEquals(WEEK + 12 * WEEK / 4, UpkeepRules.rescale(13 * WEEK, 1, 4));
        assertEquals(3 * DAY, UpkeepRules.rescale(3 * DAY, 1, 10), "la semaine en cours ne bouge pas");
        assertEquals(13 * WEEK, UpkeepRules.rescale(13 * WEEK, 4, 1), "jamais plus de trois mois");
    }

    @Test
    void treizeSemainesAuPlus() {
        assertEquals(13, UpkeepRules.payable(0, 0));
        assertEquals(12, UpkeepRules.payable(0, WEEK));
        assertEquals(12, UpkeepRules.payable(0, 1));
        assertEquals(0, UpkeepRules.payable(0, 13 * WEEK));
        assertEquals(13, UpkeepRules.payable(100 * WEEK, 90 * WEEK), "en retard : treize à la fois");
    }
}
