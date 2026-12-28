package fr.eriniumgroup.skyzer.core.text;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DurationsTest {
    @Test void unitesSimples() {
        assertEquals(30_000L, Durations.parse("30s").getAsLong());
        assertEquals(1_800_000L, Durations.parse("30m").getAsLong());
        assertEquals(43_200_000L, Durations.parse("12h").getAsLong());
        assertEquals(604_800_000L, Durations.parse("7d").getAsLong());
    }

    @Test void combinaison() {
        assertEquals(604_800_000L + 2 * 86_400_000L + 12 * 3_600_000L, Durations.parse("1w2d12h").getAsLong());
    }

    @Test void formesCourantes() {
        assertEquals(600_000L, Durations.parse("10min").getAsLong());
        assertEquals(2 * 86_400_000L, Durations.parse("2j").getAsLong());
        assertEquals(86_400_000L + 5_400_000L, Durations.parse("1j1h30min").getAsLong());
        assertTrue(Durations.parse("2jours").isEmpty());
        assertTrue(Durations.parse("1h30").isEmpty());
    }

    @Test void refus() {
        for (String s : new String[]{"", "0s", "-5m", "12", "3x", "h", "99999999999999w"}) {
            assertTrue(Durations.parse(s).isEmpty(), s);
        }
    }

    @Test void majusculesAcceptees() {
        assertEquals(3_600_000L, Durations.parse("1H").getAsLong());
    }
}
