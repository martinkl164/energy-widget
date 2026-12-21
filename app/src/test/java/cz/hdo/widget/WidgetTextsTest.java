package cz.hdo.widget;

import static org.junit.Assert.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;

/** Stavební kameny textů widgetu: zbývající čas, další úseky NT, klíče vzhledů. Celé texty testuje {@link WidgetModelTest}. */
public class WidgetTextsTest {

    private static LocalDate d(int day) { return LocalDate.of(2026, 12, day); }

    private static LocalDateTime at(int day, int h, int m) {
        return LocalDateTime.of(2026, 12, day, h, m, 30);
    }

    /** Den s mnoha krátkými úseky a klidný další den. */
    private static HdoSchedule busy() {
        Map<LocalDate, String> m = new LinkedHashMap<>();
        m.put(d(20), "00:00-02:00; 03:15-04:30; 06:30-07:15; 09:00-09:45; 11:30-12:30; 14:00-14:35;"
                + " 15:30-16:15; 17:00-18:00; 19:15-19:45; 20:30-21:15; 22:30-24:00");
        m.put(d(21), "00:00-06:00; 13:00-15:00");
        return new HdoSchedule(m);
    }

    /** Bez nezlomitelných znaků (U+2060 kolem pomlčky, U+00A0 v „+5 další“). */
    private static String plain(String s) {
        return s.replace("\u2060", "").replace('\u00A0', ' ');
    }

    @Test public void remaining() {
        assertEquals("0 min", HdoFormat.remaining(0));
        assertEquals("45 min", HdoFormat.remaining(45));
        assertEquals("1 h", HdoFormat.remaining(60));
        assertEquals("2 h 15 min", HdoFormat.remaining(135));
        assertEquals("0 min", HdoFormat.remaining(-3));
    }

    @Test public void upcomingSkipsCurrentAndPastPeriods() {
        TariffStatus next = TariffStatus.of(busy(), at(20, 10, 5));
        assertFalse(next.upcomingTomorrow);
        assertEquals(7, next.upcoming.size());
        assertEquals("11:30–12:30, 14:00–14:35, +5 další", plain(HdoFormat.periods(next.upcoming, 2, ", ")));
        assertTrue("+5 další se nezalomí", HdoFormat.periods(next.upcoming, 2, ", ").endsWith("+5\u00A0další"));
        // běžící úsek (09:00–09:45) se nepočítá, je vidět v „do 09:45“
        assertEquals(7, TariffStatus.of(busy(), at(20, 9, 10)).upcoming.size());
    }

    @Test public void upcomingFallsBackToTomorrow() {
        TariffStatus next = TariffStatus.of(busy(), at(20, 23, 0));
        assertTrue(next.upcomingTomorrow);
        assertEquals("00:00–06:00\n13:00–15:00", plain(HdoFormat.periods(next.upcoming, 3, "\n")));
        // zítřek bez dat: nic
        assertTrue(TariffStatus.of(busy(), at(21, 16, 0)).upcoming.isEmpty());
    }

    @Test public void styleKeysAreStable() {
        assertEquals(WidgetStyle.CLASSIC, WidgetStyle.fromKey(""));
        assertEquals(WidgetStyle.CLASSIC, WidgetStyle.fromKey("nonsense"));
        assertEquals(WidgetStyle.DIAL, WidgetStyle.fromKey("dial"));
        assertEquals(WidgetStyle.COUNTDOWN, WidgetStyle.fromKey("countdown"));
    }
}
