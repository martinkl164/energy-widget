package cz.hdo.widget;

import static org.junit.Assert.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;

/** Časové okrajové případy přímo na stavu tarifu: co widget i aplikace čtou, se počítá jen tady. */
public class TariffStatusTest {

    private static LocalDate d(int day) { return LocalDate.of(2026, 12, day); }

    private static LocalDateTime at(int day, int h, int m, int s) {
        return LocalDateTime.of(2026, 12, day, h, m, s);
    }

    /** Rozvrh z dvojic den, časy: schedule(d(17), "13:00-15:00", d(18), "…"). */
    private static HdoSchedule schedule(Object... dayAndTimes) {
        Map<LocalDate, String> m = new LinkedHashMap<>();
        for (int i = 0; i < dayAndTimes.length; i += 2) m.put((LocalDate) dayAndTimes[i], (String) dayAndTimes[i + 1]);
        return new HdoSchedule(m);
    }

    private static String ranges(TariffStatus s) {
        StringBuilder b = new StringBuilder();
        for (Segment g : s.upcoming) b.append(b.length() == 0 ? "" : ", ").append(g.label());
        return b.toString();
    }

    @Test public void justBeforeMidnightTheUpcomingPeriodsAreTomorrows() {
        HdoSchedule s = schedule(d(17), "13:00-15:00", d(18), "06:00-07:00; 13:00-15:00");
        TariffStatus t = TariffStatus.of(s, at(17, 23, 59, 30));
        assertEquals(TariffStatus.Kind.HIGH, t.kind);
        assertTrue(t.upcomingTomorrow);
        assertEquals("06:00–07:00, 13:00–15:00", ranges(t));
        assertEquals(6 * 60 + 1, t.minutesLeft); // minuty na hodinách: 23:59 → 06:00
        assertFalse(t.changeAtMidnight);
        assertEquals(d(18).atStartOfDay(), t.nextRedraw);
    }

    @Test public void justAfterMidnightTheUpcomingPeriodsAreTodays() {
        HdoSchedule s = schedule(d(17), "13:00-15:00", d(18), "06:00-07:00; 13:00-15:00");
        TariffStatus t = TariffStatus.of(s, at(18, 0, 0, 30));
        assertFalse(t.upcomingTomorrow);
        assertEquals("06:00–07:00, 13:00–15:00", ranges(t));
        assertEquals(6 * 60, t.minutesLeft);
    }

    @Test public void changeExactlyAtMidnightIsFlagged() {
        HdoSchedule s = schedule(d(17), "13:00-15:00", d(18), "00:00-06:00", d(19), "00:00-06:00");
        TariffStatus t = TariffStatus.of(s, at(17, 23, 30, 0));
        assertEquals(TariffStatus.Kind.HIGH, t.kind);
        assertTrue(t.switches);
        assertTrue(t.changeAtMidnight);
        assertEquals(d(18).atStartOfDay(), t.changeAt);
        assertEquals(30, t.minutesLeft);
    }

    @Test public void lowRunningThroughMidnightDoesNotChangeAtMidnight() {
        HdoSchedule s = schedule(d(17), "20:00-24:00", d(18), "00:00-06:00", d(19), "00:00-06:00");
        TariffStatus t = TariffStatus.of(s, at(17, 22, 0, 0));
        assertFalse(t.changeAtMidnight);
        assertEquals(at(18, 6, 0, 0), t.changeAt);
    }

    @Test public void endOfDownloadedDataIsMidnightAndExpiring() {
        HdoSchedule s = schedule(d(17), "00:00-06:00", d(18), "00:00-06:00; 20:00-24:00");
        TariffStatus t = TariffStatus.of(s, at(18, 22, 0, 0));
        assertEquals(TariffStatus.Kind.LOW, t.kind);
        assertFalse(t.switches);
        assertTrue(t.changeAtMidnight);
        assertEquals(120, t.minutesLeft);
        assertTrue(t.expiringWarning);
        assertTrue(t.needsFreshData());
        assertEquals(d(19).atStartOfDay(), t.changeAt);
        // zítřek nemá data: žádné zítřejší úseky
        assertTrue(t.upcoming.isEmpty());
        assertFalse(t.upcomingTomorrow);
    }

    @Test public void dayBeforeAGapWarnsAndChangeIsAtTheGap() {
        HdoSchedule s = schedule(d(17), "20:00-24:00", d(18), "00:00-24:00", d(20), "00:00-06:00"); // 19. chybí
        TariffStatus before = TariffStatus.of(s, at(17, 21, 0, 0));
        assertFalse(before.expiringWarning);
        assertFalse(before.needsFreshData());
        assertFalse(before.changeAtMidnight); // změna je až o dvě půlnoci dál
        assertEquals(d(19).atStartOfDay(), before.changeAt);
        TariffStatus day = TariffStatus.of(s, at(18, 10, 0, 0));
        assertTrue(day.expiringWarning);
        assertTrue(day.changeAtMidnight);
    }

    @Test public void gapDayAsTodayAsksForFreshDataWithoutExpiringWarning() {
        HdoSchedule s = schedule(d(17), "00:00-06:00", d(19), "00:00-06:00");
        TariffStatus t = TariffStatus.of(s, at(18, 10, 0, 0));
        assertEquals(TariffStatus.Kind.MISSING_TODAY, t.kind);
        assertFalse(t.expiringWarning); // varování je jen s dnešními daty; bez nich je výzva k obnově
        assertTrue(t.needsFreshData());
        assertTrue(t.upcoming.isEmpty());
        assertEquals(0, t.minutesLeft);
        assertFalse(t.changeAtMidnight);
    }

    @Test public void noDataAndExpiredAskForFreshData() {
        assertTrue(TariffStatus.of(null, at(17, 10, 0, 0)).needsFreshData());
        assertTrue(TariffStatus.of(schedule(d(17), "00:00-06:00"), at(18, 10, 0, 0)).needsFreshData());
        assertFalse(TariffStatus.of(schedule(d(17), "00:00-06:00", d(18), "00:00-06:00"), at(17, 10, 0, 0)).needsFreshData());
    }

    @Test public void springForwardDayDoesNotShiftWithinTheSameHour() {
        // 29. 3. 2026: v 02:00 se skočí na 03:00; změny před skokem a po něm se počítají po minutách
        LocalDate day = LocalDate.of(2026, 3, 29);
        HdoSchedule s = schedule(day, "00:00-02:00; 04:00-05:00", day.plusDays(1), "00:00-01:00");
        TariffStatus low = TariffStatus.of(s, day.atTime(1, 30));
        assertEquals(TariffStatus.Kind.LOW, low.kind);
        assertEquals(30, low.minutesLeft);
        assertEquals("04:00–05:00", ranges(low));
        TariffStatus high = TariffStatus.of(s, day.atTime(3, 30));
        assertEquals(TariffStatus.Kind.HIGH, high.kind);
        assertEquals(30, high.minutesLeft);
        assertEquals("04:00–05:00", ranges(high));
    }

    @Test public void springForwardCountsTheMinutesActuallyElapsed() {
        // 01:30 → 04:00 přes vynechanou hodinu: na hodinách 150 minut, ve skutečnosti 90
        LocalDate day = LocalDate.of(2026, 3, 29);
        HdoSchedule s = schedule(day, "00:00-01:00; 04:00-05:00", day.plusDays(1), "00:00-01:00");
        TariffStatus t = TariffStatus.of(s, day.atTime(1, 30, 30));
        assertEquals(TariffStatus.Kind.HIGH, t.kind);
        assertEquals(day.atTime(4, 0), t.changeAt);
        assertEquals(90, t.minutesLeft);
    }

    @Test public void aSwitchInTheMissingSpringHourHappensAtTheJump() {
        // 29. 3. 2026: 02:30 na hodinách nenastane; přepnutí i překreslení patří do okamžiku posunu (za 30 minut)
        LocalDate day = LocalDate.of(2026, 3, 29);
        HdoSchedule s = schedule(day, "02:30-04:00", day.plusDays(1), "00:00-01:00");
        LocalDateTime now = day.atTime(1, 30);
        TariffStatus t = TariffStatus.of(s, now);
        assertEquals(day.atTime(2, 30), t.changeAt);
        assertEquals(30, t.minutesLeft);
    }

    @Test public void fallBackCountsTheMinutesActuallyElapsed() {
        // 25. 10. 2026: 02:00–03:00 se opakuje; 01:30 → 04:00 je na hodinách 150 minut, ve skutečnosti 210
        LocalDate day = LocalDate.of(2026, 10, 25);
        HdoSchedule s = schedule(day, "00:00-01:00; 04:00-05:00", day.plusDays(1), "00:00-01:00");
        TariffStatus t = TariffStatus.of(s, day.atTime(1, 30, 30));
        assertEquals(TariffStatus.Kind.HIGH, t.kind);
        assertEquals(day.atTime(4, 0), t.changeAt);
        assertEquals(210, t.minutesLeft);
    }

    @Test public void fallBackDayChangeAtMidnightStillFlagged() {
        // 25. 10. 2026: den má 25 hodin, rozvrh ale 1440 minut na hodinách
        LocalDate day = LocalDate.of(2026, 10, 25);
        HdoSchedule s = schedule(day, "20:00-24:00", day.plusDays(1), "00:00-06:00");
        TariffStatus t = TariffStatus.of(s, day.atTime(23, 0));
        assertEquals(TariffStatus.Kind.LOW, t.kind);
        assertEquals(day.plusDays(1).atTime(6, 0), t.changeAt);
        TariffStatus end = TariffStatus.of(schedule(day, "20:00-24:00"), day.atTime(23, 0));
        assertTrue(end.changeAtMidnight);
        assertEquals(60, end.minutesLeft);
    }
}
