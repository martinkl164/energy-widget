package cz.hdo.widget;

import static org.junit.Assert.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;

/** Texty vzhledů widgetu: další úseky, zbývající čas, čas v ciferníku. Stejné výstupy má demo/index.html. */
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
        UpcomingPeriods next = UpcomingPeriods.of(busy(), at(20, 10, 5));
        assertFalse(next.tomorrow);
        assertEquals(7, next.segments.size());
        assertEquals("11:30–12:30, 14:00–14:35, +5 další", plain(next.text(2, ", ")));
        assertTrue("+5 další se nezalomí", next.text(2, ", ").endsWith("+5\u00A0další"));
        // běžící úsek (09:00–09:45) se nepočítá, je vidět v „do 09:45“
        assertEquals(7, UpcomingPeriods.of(busy(), at(20, 9, 10)).segments.size());
    }

    @Test public void upcomingFallsBackToTomorrow() {
        UpcomingPeriods next = UpcomingPeriods.of(busy(), at(20, 23, 0));
        assertTrue(next.tomorrow);
        assertEquals("00:00–06:00\n13:00–15:00", plain(next.text(3, "\n")));
        // zítřek bez dat: nic
        assertTrue(UpcomingPeriods.of(busy(), at(21, 16, 0)).isEmpty());
    }

    @Test public void classicLineShowsOnlyUpcoming() {
        HdoSchedule s = busy();
        UpcomingPeriods busyMorning = UpcomingPeriods.of(s, at(20, 10, 5));
        assertEquals("Další NT: 11:30–12:30, 14:00–14:35, 15:30–16:15, +4 další",
                plain(HdoWidget.classicUpcoming(busyMorning, false)));
        // 2×2: jen dva úseky, ať se „+N další“ vejde do dvou řádků
        assertEquals("Další NT: 11:30–12:30, 14:00–14:35, +5 další",
                plain(HdoWidget.classicUpcoming(busyMorning, true)));
        assertEquals("Zítra NT: 00:00–06:00, 13:00–15:00",
                plain(HdoWidget.classicUpcoming(UpcomingPeriods.of(s, at(20, 23, 0)), false)));
        assertEquals("Dnes už žádný NT", HdoWidget.classicUpcoming(UpcomingPeriods.of(s, at(21, 16, 0)), false));
    }

    @Test public void classicHighNamesNextLowPeriodOnce() {
        HdoSchedule s = busy();
        UpcomingPeriods next = UpcomingPeriods.of(s, at(20, 10, 5)); // VT, NT začne 11:30
        assertEquals("NT 11:30–12:30", plain(HdoWidget.classicNextNt(next, false)));
        assertEquals("NT 11:30–12:30", plain(HdoWidget.classicNextNt(next, true)));
        assertEquals("Pak NT: 14:00–14:35, 15:30–16:15, +4 další", plain(HdoWidget.classicAfterNext(next, false)));
        assertEquals("Pak NT: 14:00–14:35, +5 další", plain(HdoWidget.classicAfterNext(next, true)));

        // zítřek: jen dva úseky
        next = UpcomingPeriods.of(s, at(21, 7, 0)); // 21. 12. VT, NT 13:00–15:00 je poslední
        assertEquals("NT 13:00–15:00", plain(HdoWidget.classicNextNt(next, false)));
        assertEquals("Pak už dnes žádný NT", HdoWidget.classicAfterNext(next, false));

        Map<LocalDate, String> m = new LinkedHashMap<>();
        m.put(d(20), "00:00-06:00");
        m.put(d(21), "06:00-08:00");
        next = UpcomingPeriods.of(new HdoSchedule(m), at(20, 20, 0));
        assertEquals("NT zítra 06:00–08:00", plain(HdoWidget.classicNextNt(next, false)));
        assertEquals("Zítra už žádný další NT", HdoWidget.classicAfterNext(next, false));
        // 2×2: „NT zítra 06:00–08:00“ se na řádek nevejde, časy jdou dolů a „zítra“ se neopakuje
        assertEquals("NT zítra", HdoWidget.classicNextNt(next, true));
        assertEquals("06:00–08:00", plain(HdoWidget.classicAfterNext(next, true)));
    }

    @Test public void noDataSaysWhatHappenedThenWhatToDo() {
        assertEquals("Časy vypršely", HdoWidget.classicNoTodayTitle(TariffStatus.Kind.EXPIRED));
        assertEquals("Dnes chybí časy", HdoWidget.classicNoTodayTitle(TariffStatus.Kind.MISSING_TODAY));
        assertEquals("Bez časů NT", HdoWidget.classicNoTodayTitle(TariffStatus.Kind.NO_DATA));
        assertEquals("Klepněte a obnovte", plain(HdoWidget.classicNoTodayAction(TariffStatus.Kind.EXPIRED)));
        assertEquals("Klepněte a stáhněte je", HdoWidget.classicNoTodayAction(TariffStatus.Kind.NO_DATA));
        assertEquals("Klepněte a obnovte", plain(HdoWidget.dialNoTodayAction(TariffStatus.Kind.MISSING_TODAY)));
        assertEquals("Klepněte a stáhněte časy", HdoWidget.dialNoTodayAction(TariffStatus.Kind.NO_DATA));
    }

    @Test public void noDataAddsContextLine() {
        Map<LocalDate, String> m = new LinkedHashMap<>();
        m.put(d(16), "00:00-06:00");
        m.put(d(21), "00:00-06:00");
        HdoSchedule s = new HdoSchedule(m);
        assertEquals("Platily do 21. 12.", plain(HdoWidget.classicNoTodayContext(TariffStatus.Kind.EXPIRED, s, d(23))));
        // datum se nezalomí mezi dnem a měsícem
        assertEquals("Platily do 21.\u00A012.", HdoWidget.classicNoTodayContext(TariffStatus.Kind.EXPIRED, s, d(23)));
        assertEquals("Další jsou až od 21. 12.", plain(HdoWidget.classicNoTodayContext(TariffStatus.Kind.MISSING_TODAY, s, d(18))));
        assertEquals("Stačí EAN z vyúčtování", HdoWidget.classicNoTodayContext(TariffStatus.Kind.NO_DATA, s, d(18)));
    }

    @Test public void countdownCornerShowsNextLowPeriod() {
        HdoSchedule s = busy();
        assertEquals("další NT 14:00–14:35", plain(HdoWidget.countdownNext(UpcomingPeriods.of(s, at(20, 12, 0)))));
        assertEquals("zítra NT 00:00–06:00", plain(HdoWidget.countdownNext(UpcomingPeriods.of(s, at(20, 23, 0)))));
    }

    @Test public void dialShowsSwitchTimeWithoutTariffName() {
        HdoSchedule s = busy();
        LocalDateTime now = at(20, 10, 5);
        TariffStatus st = TariffStatus.of(s, now);
        assertEquals("do", HdoWidget.dialLabel(st, now));
        assertEquals("11:30", HdoWidget.dialTime(st, now));

        // 23:00 na NT, ten běží přes půlnoc až do 06:00 zítra
        now = at(20, 23, 0);
        st = TariffStatus.of(s, now);
        assertTrue(st.switches);
        assertEquals("do zítra", HdoWidget.dialLabel(st, now));
        assertEquals("06:00", HdoWidget.dialTime(st, now));

        // po posledním úseku dat: přepnutí už nenastane, ukáže se konec dat
        now = at(21, 16, 0);
        st = TariffStatus.of(s, now);
        assertFalse(st.switches);
        assertEquals("data do", HdoWidget.dialLabel(st, now));
        assertEquals("24:00", HdoWidget.dialTime(st, now));
    }

    @Test public void smallDialNamesTheTariff() {
        HdoSchedule s = busy();
        LocalDateTime now = at(20, 10, 5);
        assertEquals("VT do", HdoWidget.dialNarrowLabel(TariffStatus.of(s, now), now));
        now = at(20, 23, 0);
        assertEquals("NT do zítra", HdoWidget.dialNarrowLabel(TariffStatus.of(s, now), now));
        // konec dat bez přepnutí: tarif trvá aspoň do času v kruhu
        now = at(21, 16, 0);
        assertEquals("VT do", HdoWidget.dialNarrowLabel(TariffStatus.of(s, now), now));
    }

    @Test public void dialMidnightIs2400() {
        Map<LocalDate, String> m = new LinkedHashMap<>();
        m.put(d(20), "22:00-24:00");
        m.put(d(21), "06:00-08:00");
        HdoSchedule s = new HdoSchedule(m);
        LocalDateTime now = at(20, 22, 30);
        TariffStatus st = TariffStatus.of(s, now);
        assertEquals("do", HdoWidget.dialLabel(st, now));
        assertEquals("24:00", HdoWidget.dialTime(st, now));
    }

    @Test public void styleKeysAreStable() {
        assertEquals(WidgetStyle.CLASSIC, WidgetStyle.fromKey(""));
        assertEquals(WidgetStyle.CLASSIC, WidgetStyle.fromKey("nonsense"));
        assertEquals(WidgetStyle.DIAL, WidgetStyle.fromKey("dial"));
        assertEquals(WidgetStyle.COUNTDOWN, WidgetStyle.fromKey("countdown"));
    }
}
