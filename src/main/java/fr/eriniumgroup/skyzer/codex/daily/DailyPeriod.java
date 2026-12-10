package fr.eriniumgroup.skyzer.codex.daily;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** Le « jour de jeu » commence à {@code reset_time} dans le fuseau choisi. */
public final class DailyPeriod {

    private DailyPeriod() {}

    public static long dayKey(Instant now, ZoneId zone, LocalTime resetTime) {
        LocalDate date = now.atZone(zone).toLocalDate();
        // une heure sautée par le passage à l'heure d'été est décalée par ZonedDateTime.of
        if (now.isBefore(ZonedDateTime.of(date, resetTime, zone).toInstant())) {
            date = date.minusDays(1);
        }
        return date.toEpochDay();
    }

    public static Instant nextReset(Instant now, ZoneId zone, LocalTime resetTime) {
        LocalDate next = LocalDate.ofEpochDay(dayKey(now, zone, resetTime) + 1);
        return ZonedDateTime.of(next, resetTime, zone).toInstant();
    }
}
