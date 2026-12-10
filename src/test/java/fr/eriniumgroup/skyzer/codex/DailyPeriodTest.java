package fr.eriniumgroup.skyzer.codex;

import fr.eriniumgroup.skyzer.codex.daily.DailyPeriod;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DailyPeriodTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");
    private static final LocalTime SIX = LocalTime.of(6, 0);

    private static Instant at(String local) {
        return LocalDateTime.parse(local).atZone(PARIS).toInstant();
    }

    @Test
    void frontiereSixHeures() {
        assertEquals(LocalDate.of(2026, 12, 8).toEpochDay(), DailyPeriod.dayKey(at("2026-12-09T05:59"), PARIS, SIX));
        assertEquals(LocalDate.of(2026, 12, 9).toEpochDay(), DailyPeriod.dayKey(at("2026-12-09T06:00"), PARIS, SIX));
    }

    @Test
    void prochaineReinitialisation() {
        assertEquals(at("2026-12-09T06:00"), DailyPeriod.nextReset(at("2026-12-09T05:59"), PARIS, SIX));
        assertEquals(at("2026-12-10T06:00"), DailyPeriod.nextReset(at("2026-12-09T06:00"), PARIS, SIX));
    }
}
