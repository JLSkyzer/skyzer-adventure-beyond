package fr.eriniumgroup.skyzer.contracts;

import fr.eriniumgroup.skyzer.contracts.draw.RerollPricing;
import fr.eriniumgroup.skyzer.contracts.draw.ResetClock;
import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import org.junit.jupiter.api.Test;

import java.time.*;

import static org.junit.jupiter.api.Assertions.*;

class ResetClockTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");
    private final ResetClock clock = new ResetClock(PARIS, LocalTime.of(6, 0), DayOfWeek.MONDAY);

    private static Instant at(String local) {
        return LocalDateTime.parse(local).atZone(PARIS).toInstant();
    }

    private LocalDateTime start(ContractPeriod p, String now) {
        return clock.periodStart(p, at(now)).toLocalDateTime();
    }

    @Test
    void quotidien() {
        assertEquals(LocalDateTime.parse("2026-12-08T06:00"), start(ContractPeriod.DAILY, "2026-12-09T05:59"));
        assertEquals(LocalDateTime.parse("2026-12-09T06:00"), start(ContractPeriod.DAILY, "2026-12-09T06:00"));
    }

    @Test
    void hebdomadaire() {
        assertEquals(LocalDate.parse("2026-12-07"), start(ContractPeriod.WEEKLY, "2026-12-09T12:00").toLocalDate());
        assertEquals(LocalDate.parse("2026-11-30"), start(ContractPeriod.WEEKLY, "2026-12-07T05:00").toLocalDate());
    }

    @Test
    void heureSauteeEnEte() {
        ResetClock early = new ResetClock(PARIS, LocalTime.of(2, 30), DayOfWeek.MONDAY);
        assertEquals(LocalTime.of(3, 30),
                early.periodStart(ContractPeriod.DAILY, at("2026-03-29T12:00")).toLocalTime());
    }

    @Test
    void cleCroissante() {
        assertEquals(clock.periodKey(ContractPeriod.DAILY, at("2026-12-09T07:00")) + 1,
                clock.periodKey(ContractPeriod.DAILY, at("2026-12-10T07:00")));
    }

    @Test
    void prixDesRerolls() {
        RerollPricing p = new RerollPricing(1, new long[]{500, 1000, 2000, 4000});
        assertEquals(0, p.priceOf(0));
        assertEquals(500, p.priceOf(1));
        assertEquals(4000, p.priceOf(4));
        assertEquals(4000, p.priceOf(9));
    }
}
