package fr.eriniumgroup.skyzer.contracts.draw;

import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;

/** Frontières des périodes au fuseau du serveur ; une heure locale inexistante (heure d'été) est décalée. */
public record ResetClock(ZoneId zone, LocalTime resetTime, DayOfWeek weeklyDay) {

    public ZonedDateTime periodStart(ContractPeriod p, Instant now) {
        LocalDate date = now.atZone(zone).toLocalDate();
        if (p == ContractPeriod.WEEKLY) {
            date = date.with(TemporalAdjusters.previousOrSame(weeklyDay));
        }
        ZonedDateTime start = ZonedDateTime.of(date, resetTime, zone);
        if (start.toInstant().isAfter(now)) {
            start = ZonedDateTime.of(date.minusDays(p == ContractPeriod.WEEKLY ? 7 : 1), resetTime, zone);
        }
        return start;
    }

    public ZonedDateTime nextReset(ContractPeriod p, Instant now) {
        LocalDate next = periodStart(p, now).toLocalDate().plusDays(p == ContractPeriod.WEEKLY ? 7 : 1);
        return ZonedDateTime.of(next, resetTime, zone);
    }

    /** Jour (époque) du début de la période : croît d'une période à l'autre. */
    public long periodKey(ContractPeriod p, Instant now) {
        return periodStart(p, now).toLocalDate().toEpochDay();
    }
}
