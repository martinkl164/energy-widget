package cz.hdo.widget;

import static org.junit.Assert.assertEquals;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import org.junit.Test;

/** Český čas pro telefon v libovolném pásmu: co je teď, kolik zbývá a kdy se má widget překreslit. */
public class TariffClockTest {

    private static final String[] PHONE_ZONES = {"Europe/Prague", "Europe/London", "Pacific/Auckland", "America/Los_Angeles"};

    /** Hodiny telefonu v pásmu zone, na kterých je právě okamžik utc. */
    private static TariffClock phone(String zone, String utc) {
        return new TariffClock(Clock.fixed(Instant.parse(utc), ZoneId.of(zone)));
    }

    private static LocalDateTime t(String wallTime) {
        return LocalDateTime.parse(wallTime);
    }

    @Test public void nowIsCzechTimeInAnyPhoneZone() {
        for (String zone : PHONE_ZONES) {
            assertEquals(zone, t("2026-12-17T13:30:15"), phone(zone, "2026-12-17T12:30:15Z").now()); // zimní čas
            assertEquals(zone, t("2026-07-01T13:30"), phone(zone, "2026-07-01T11:30:00Z").now()); // letní čas
        }
    }

    @Test public void theDayChangesAtCzechMidnight() {
        for (String zone : PHONE_ZONES) {
            assertEquals(zone, LocalDate.of(2026, 12, 17), phone(zone, "2026-12-17T22:59:59Z").today());
            assertEquals(zone, LocalDate.of(2026, 12, 18), phone(zone, "2026-12-17T23:00:00Z").today());
        }
    }

    @Test public void nowOnTheNightsWhenTheClocksChange() {
        assertEquals(t("2026-03-29T01:59:59"), phone("Europe/London", "2026-03-29T00:59:59Z").now());
        assertEquals(t("2026-03-29T03:00"), phone("Europe/London", "2026-03-29T01:00:00Z").now());
        assertEquals(t("2026-10-25T02:30"), phone("Europe/London", "2026-10-25T00:30:00Z").now());
        assertEquals(t("2026-10-25T02:30"), phone("Europe/London", "2026-10-25T01:30:00Z").now());
    }

    @Test public void aScheduleTimeHappensAtItsCzechInstant() {
        assertEquals(Instant.parse("2026-12-17T12:00:00Z"), TariffClock.instantOf(t("2026-12-17T13:00")));
        assertEquals(Instant.parse("2026-07-01T11:00:00Z"), TariffClock.instantOf(t("2026-07-01T13:00")));
        assertEquals("česká půlnoc", Instant.parse("2026-12-17T23:00:00Z"), TariffClock.instantOf(t("2026-12-18T00:00")));
    }

    /** 29. 3. 2026 po 01:59 následuje 03:00: čas mezi tím nastane v okamžiku posunu, ne o hodinu později. */
    @Test public void aTimeInTheSpringGapHappensAtTheJump() {
        Instant jump = Instant.parse("2026-03-29T01:00:00Z");
        for (String missing : new String[] {"02:00", "02:30", "02:59"}) {
            assertEquals(missing, jump, TariffClock.instantOf(t("2026-03-29T" + missing)));
        }
        assertEquals(jump, TariffClock.instantOf(t("2026-03-29T03:00")));
    }

    /** 25. 10. 2026 je 02:00–02:59 dvakrát: platí poprvé. */
    @Test public void aRepeatedAutumnTimeIsItsFirstOccurrence() {
        assertEquals(Instant.parse("2026-10-25T00:30:00Z"), TariffClock.instantOf(t("2026-10-25T02:30")));
        assertEquals(Instant.parse("2026-10-25T02:00:00Z"), TariffClock.instantOf(t("2026-10-25T03:00")));
    }

    @Test public void minutesUntilAreRealMinutesFromTheWholeMinute() {
        assertEquals(30, TariffClock.minutesUntil(t("2026-12-17T13:30:59"), t("2026-12-17T14:00")));
        assertEquals("přes jarní posun", 90, TariffClock.minutesUntil(t("2026-03-29T01:30"), t("2026-03-29T04:00")));
        assertEquals("do jarní mezery", 30, TariffClock.minutesUntil(t("2026-03-29T01:30"), t("2026-03-29T02:30")));
        assertEquals("přes podzimní posun", 210, TariffClock.minutesUntil(t("2026-10-25T01:30"), t("2026-10-25T04:00")));
        assertEquals("podzimní den má 25 hodin", 25 * 60, TariffClock.minutesUntil(t("2026-10-25T00:00"), t("2026-10-26T00:00")));
        assertEquals("nikdy záporné", 0, TariffClock.minutesUntil(t("2026-12-17T14:00"), t("2026-12-17T13:00")));
    }

    // ------------------------------------------------------------------ hodiny a stav tarifu dohromady

    /** Telefon v Londýně, v Praze 13:30, NT skončil ve 13:00: vysoký tarif a překreslení v pravý okamžik. */
    @Test public void phoneInLondonShowsTheTariffAtHome() {
        LocalDate day = LocalDate.of(2026, 12, 17);
        HdoSchedule s = new HdoSchedule(Map.of(day, "11:00-13:00; 14:00-15:00", day.plusDays(1), "11:00-13:00"));
        TariffStatus status = TariffStatus.of(s, phone("Europe/London", "2026-12-17T12:30:00Z").now());
        assertEquals(TariffStatus.Kind.HIGH, status.kind);
        assertEquals("NT od 14:00", status.detail);
        assertEquals(30, status.minutesLeft);
        assertEquals(Instant.parse("2026-12-17T13:00:00Z"), TariffClock.instantOf(status.nextRedraw));
    }

    /** 01:30 v noci jarního posunu, přepnutí ve 02:30: zbývající minuty končí přesně tehdy, kdy se widget překreslí. */
    @Test public void minutesLeftAndTheRedrawAgreeInTheSpringGap() {
        LocalDate day = LocalDate.of(2026, 3, 29);
        HdoSchedule s = new HdoSchedule(Map.of(day, "02:30-04:00", day.plusDays(1), "00:00-01:00"));
        Instant now = Instant.parse("2026-03-29T00:30:00Z");
        TariffStatus status = TariffStatus.of(s, phone("Europe/London", now.toString()).now());
        assertEquals(30, status.minutesLeft);
        assertEquals(now.plusSeconds(30 * 60), TariffClock.instantOf(status.nextRedraw));
    }
}
