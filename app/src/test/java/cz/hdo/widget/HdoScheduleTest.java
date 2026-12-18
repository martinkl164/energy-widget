package cz.hdo.widget;

import static org.junit.Assert.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.Test;

public class HdoScheduleTest {

    private static LocalDate d(int day) { return LocalDate.of(2026, 12, day); }

    private static LocalDateTime at(int day, int h, int m) {
        return LocalDateTime.of(2026, 12, day, h, m, 30);
    }

    /** Každý den jiné časy, jako u ČEZ. */
    private static HdoSchedule week() {
        Map<LocalDate, String> m = new LinkedHashMap<>();
        m.put(d(17), "00:00-06:00; 13:00-15:00");
        m.put(d(18), "00:00-05:30; 12:00-14:30; 20:00-24:00");
        m.put(d(19), "00:00-07:00");
        return new HdoSchedule(m);
    }

    // ---------------------------------------------------------------- rozvrh

    @Test public void lowAndHighPerDay() {
        HdoSchedule s = week();
        assertTrue(s.isLow(at(17, 5, 59)));
        assertFalse(s.isLow(at(17, 6, 0)));
        assertTrue(s.isLow(at(17, 14, 0)));
        assertFalse(s.isLow(at(18, 5, 45)));
        assertTrue(s.isLow(at(18, 12, 0)));
    }

    @Test public void nextSwitchUsesEachDaysOwnTimes() {
        HdoSchedule s = week();
        assertEquals(LocalDateTime.of(2026, 12, 17, 13, 0), s.nextSwitch(at(17, 7, 0)));
        assertEquals(LocalDateTime.of(2026, 12, 18, 0, 0), s.nextSwitch(at(17, 20, 0)));
        assertEquals(LocalDateTime.of(2026, 12, 18, 5, 30), s.nextSwitch(at(18, 1, 0)));
    }

    @Test public void lowAcrossMidnightDoesNotSwitchAtMidnight() {
        // 18.12. 20:00-24:00 navazuje na 19.12. 00:00-07:00
        assertEquals(LocalDateTime.of(2026, 12, 19, 7, 0), week().nextSwitch(at(18, 21, 0)));
    }

    @Test public void nextSwitchIsNullAtEndOfData() {
        assertNull(week().nextSwitch(at(19, 8, 0)));
        assertEquals(LocalDateTime.of(2026, 12, 20, 0, 0), week().validUntil());
        assertFalse(week().hasData(d(20)));
    }

    @Test public void dataEndFindsGapInsideData() {
        Map<LocalDate, String> m = new LinkedHashMap<>();
        m.put(d(17), "00:00-06:00");
        m.put(d(18), "00:00-06:00");
        m.put(d(20), "00:00-06:00"); // 19. chybí
        HdoSchedule s = new HdoSchedule(m);
        assertEquals(d(19).atStartOfDay(), s.dataEnd(at(17, 10, 0)));
        assertNull(s.nextSwitch(at(18, 10, 0)));
        assertNull(s.segments(d(19)));
        assertEquals("neznámé", s.describeDay(d(19)));
    }

    @Test public void segmentsAndDescribeDay() {
        List<Segment> segs = week().segments(d(18));
        assertEquals(3, segs.size());
        assertEquals("20:00–24:00", segs.get(2).label());
        assertTrue(segs.get(1).contains(12 * 60));
        assertTrue(segs.get(0).isOverAt(6 * 60));
        assertEquals("00:00–05:30, 12:00–14:30, 20:00–24:00", week().describeDay(d(18)));
        assertEquals("neznámé", week().describeDay(d(25)));
    }

    @Test public void overnightIntervalAndEmptyDay() {
        Map<LocalDate, String> m = new LinkedHashMap<>();
        m.put(d(17), "22:00-06:00");
        m.put(d(18), "");
        HdoSchedule s = new HdoSchedule(m);
        assertEquals("00:00–06:00, 22:00–24:00", s.describeDay(d(17)));
        assertEquals("žádný NT", s.describeDay(d(18)));
    }

    @Test public void fromRowsFiltersSignalAndMergesSameDate() {
        List<SignalRow> rows = Arrays.asList(
                new SignalRow("bojler", d(17), "00:00-06:00"),
                new SignalRow("bojler", d(17), "13:00-15:00"),
                new SignalRow("topeni", d(17), "10:00-12:00"));
        HdoSchedule s = HdoSchedule.fromRows(rows, "bojler");
        assertEquals("00:00–06:00, 13:00–15:00", s.describeDay(d(17)));
        assertNull(HdoSchedule.fromRows(rows, "neexistuje"));
        assertEquals(Arrays.asList("bojler", "topeni"), SignalRow.signalNames(rows));
    }

    // ---------------------------------------------------------------- stav tarifu

    @Test public void statusLowAndHigh() {
        TariffStatus low = TariffStatus.of(week(), at(17, 14, 0));
        assertEquals(TariffStatus.Kind.LOW, low.kind);
        assertEquals("do 15:00", low.detail);
        assertEquals(LocalDateTime.of(2026, 12, 17, 15, 0), low.nextRedraw);

        TariffStatus high = TariffStatus.of(week(), at(17, 20, 0));
        assertEquals(TariffStatus.Kind.HIGH, high.kind);
        assertEquals("NT od půlnoci", high.detail);
    }

    @Test public void statusRedrawsAtMidnightEvenWithoutSwitch() {
        // NT 20:00 → 07:00 další den bez přepnutí; widget se přesto musí o půlnoci překreslit (nový den)
        TariffStatus s = TariffStatus.of(week(), at(18, 21, 0));
        assertEquals("do zítra 07:00", s.detail);
        assertEquals(d(19).atStartOfDay(), s.nextRedraw);
    }

    @Test public void statusAtGapInData() {
        Map<LocalDate, String> m = new LinkedHashMap<>();
        m.put(d(17), "20:00-24:00");
        m.put(d(18), "00:00-24:00");
        m.put(d(20), "00:00-06:00");
        TariffStatus s = TariffStatus.of(new HdoSchedule(m), at(17, 21, 0));
        assertEquals("do so 00:00 (dál chybí data)", s.detail);
        assertEquals(d(18).atStartOfDay(), s.nextRedraw);
    }

    @Test public void statusExpiringAndExpired() {
        // varuje až poslední den dat (data do 19. 12.)
        assertFalse(TariffStatus.of(week(), at(17, 10, 0)).expiringSoon);
        assertFalse(TariffStatus.of(week(), at(18, 10, 0)).expiringSoon);
        assertTrue(TariffStatus.of(week(), at(19, 10, 0)).expiringSoon);
        TariffStatus expired = TariffStatus.of(week(), at(20, 10, 0));
        assertEquals(TariffStatus.Kind.EXPIRED, expired.kind);
        assertNull(expired.nextRedraw);
        assertEquals(TariffStatus.Kind.NO_DATA, TariffStatus.of(null, at(17, 10, 0)).kind);
    }

    @Test public void warnsOnTheDayBeforeAGap() {
        Map<LocalDate, String> m = new LinkedHashMap<>();
        m.put(d(17), "00:00-06:00");
        m.put(d(18), "00:00-06:00");
        m.put(d(20), "00:00-06:00"); // 19. chybí
        HdoSchedule s = new HdoSchedule(m);
        assertFalse(TariffStatus.of(s, at(17, 10, 0)).expiringSoon);
        assertTrue(TariffStatus.of(s, at(18, 10, 0)).expiringSoon);
    }

    @Test public void missingTodayWithLaterDataIsNotExpired() {
        // ČEZ nezveřejnil 18. 12., ale 19. a 20. data jsou
        Map<LocalDate, String> m = new LinkedHashMap<>();
        m.put(d(17), "00:00-06:00");
        m.put(d(19), "00:00-06:00");
        m.put(d(20), "00:00-06:00");
        TariffStatus s = TariffStatus.of(new HdoSchedule(m), at(18, 10, 0));
        assertEquals(TariffStatus.Kind.MISSING_TODAY, s.kind);
        assertFalse(s.hasToday());
        // o půlnoci se widget sám vrátí k časům z 19. 12.
        assertEquals(d(19).atStartOfDay(), s.nextRedraw);
        assertEquals(TariffStatus.Kind.LOW, TariffStatus.of(new HdoSchedule(m), d(19).atStartOfDay()).kind);
    }

    @Test public void formattingIgnoresDeviceLocale() {
        Locale saved = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG")); // arabské číslice
            assertEquals("06:05", HdoFormat.time(6 * 60 + 5));
            assertEquals("NT od půlnoci", TariffStatus.of(week(), at(17, 20, 0)).detail);
        } finally {
            Locale.setDefault(saved);
        }
    }
}
