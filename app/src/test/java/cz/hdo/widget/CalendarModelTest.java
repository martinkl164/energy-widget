package cz.hdo.widget;

import static org.junit.Assert.*;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.AfterClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;

/** Co ukáže hlavní obrazovka aplikace: karta stavu, formulář nahoře, řádek pro každý den a patička. */
public class CalendarModelTest {

    private static LocalDate d(int day) { return LocalDate.of(2026, 12, day); }

    private static LocalDateTime at(int day, int h, int m) { return LocalDateTime.of(2026, 12, day, h, m, 30); }

    private static final CalendarModelFixture FIXTURE = new CalendarModelFixture(CalendarModelTest.class);
    @Rule public final TestRule countsTests = FIXTURE.counter();

    @AfterClass public static void writeFixture() throws IOException {
        FIXTURE.write();
    }

    private static HdoSchedule schedule(String name, String... dayThenTimes) {
        Map<LocalDate, String> m = new LinkedHashMap<>();
        for (int i = 0; i < dayThenTimes.length; i += 2) m.put(d(Integer.parseInt(dayThenTimes[i])), dayThenTimes[i + 1]);
        return FIXTURE.schedule(name, m);
    }

    /** Běžné dny 18.–22. 12.: NT 00:00–06:00, 13:00–15:00 a 20:00–22:00. 20. 12. je neděle. */
    private static HdoSchedule usual() {
        String day = "00:00-06:00; 13:00-15:00; 20:00-22:00";
        return schedule("usual", "18", day, "19", day, "20", day, "21", day, "22", day);
    }

    /** 18. a 21. 12. s daty, 19. a 20. bez. */
    private static HdoSchedule gap() {
        return schedule("gap", "18", "00:00-06:00", "21", "00:00-06:00");
    }

    private static HdoSchedule quiet() {
        return schedule("quiet", "20", "", "21", "00:00-06:00");
    }

    private static CalendarModel model(HdoSchedule s, LocalDateTime now) { return FIXTURE.model(s, now); }

    // ------------------------------------------------------------------ karta stavu

    @Test public void noDataShowsOnlyTheDownloadForm() {
        CalendarModel m = model(null, at(20, 10, 0));
        assertFalse(m.hasData);
        assertNull(m.tone);
        assertNull(m.statusTitle);
        assertNull(m.statusDetail);
        assertNull(m.statusWarning);
        assertTrue(m.days.isEmpty());
        assertNull(m.footText);
        assertTrue(m.downloadOnTop);
        assertEquals("Stáhnout časy od ČEZ", m.downloadTitle);
    }

    @Test public void lowTariffCard() {
        CalendarModel m = model(usual(), at(20, 13, 30));
        assertTrue(m.hasData);
        assertEquals(CalendarModel.StatusTone.LOW, m.tone);
        assertEquals("Teď běží nízký tarif", m.statusTitle);
        assertEquals("do 15:00", m.statusDetail);
        assertNull(m.statusWarning);
        assertFalse(m.downloadOnTop);
        assertEquals("Obnovit časy od ČEZ", m.downloadTitle);
    }

    @Test public void highTariffCard() {
        CalendarModel m = model(usual(), at(20, 10, 0));
        assertEquals(CalendarModel.StatusTone.HIGH, m.tone);
        assertEquals("Teď běží vysoký tarif", m.statusTitle);
        assertEquals("NT od 13:00", m.statusDetail);
        assertNull(m.statusWarning);
        assertFalse(m.downloadOnTop);
    }

    @Test public void expiringSoonWarnsAndPutsTheFormOnTop() {
        CalendarModel m = model(usual(), at(22, 10, 0));
        assertEquals(CalendarModel.StatusTone.HIGH, m.tone);
        assertEquals("⚠ Data jen do 22. 12. – obnovte je níže", m.statusWarning);
        assertTrue(m.downloadOnTop);
    }

    @Test public void missingTodayCard() {
        CalendarModel m = model(gap(), at(19, 10, 0));
        assertEquals(CalendarModel.StatusTone.EXPIRED, m.tone);
        assertEquals("Dnes chybí časy", m.statusTitle);
        assertEquals("stáhněte nové časy níže", m.statusDetail);
        assertNull(m.statusWarning);
        assertTrue(m.downloadOnTop);
    }

    @Test public void expiredCard() {
        CalendarModel m = model(usual(), at(23, 10, 0));
        assertEquals(CalendarModel.StatusTone.EXPIRED, m.tone);
        assertEquals("Časy vypršely", m.statusTitle);
        assertEquals("stáhněte nové časy níže", m.statusDetail);
        assertTrue(m.downloadOnTop);
        assertTrue(m.days.isEmpty());
        assertEquals("Data platila do úterý 22. 12. Opište nový kód a stáhněte aktuální časy.", m.footText);
    }

    @Test public void appAndWidgetSayTheSameForMissingTodayAndExpired() {
        assertEquals(TariffStatus.NoToday.title(TariffStatus.Kind.MISSING_TODAY), model(gap(), at(19, 10, 0)).statusTitle);
        assertEquals(TariffStatus.NoToday.title(TariffStatus.Kind.EXPIRED), model(usual(), at(23, 10, 0)).statusTitle);
    }

    // ------------------------------------------------------------------ řádky dnů

    @Test public void todayRowAndWeekend() {
        CalendarModel m = model(usual(), at(20, 13, 30)); // neděle
        assertEquals(3, m.days.size());
        CalendarModel.Day today = m.days.get(0), monday = m.days.get(1);
        assertEquals("Dnes", today.name);
        assertEquals("20.", today.dayOfMonth);
        assertEquals("pro", today.month);
        assertTrue(today.today);
        assertTrue(today.weekend);
        assertEquals(Integer.valueOf(13 * 60 + 30), today.nowMinute);
        assertEquals("pondělí", monday.name);
        assertFalse(monday.today);
        assertFalse(monday.weekend);
        assertNull(monday.nowMinute);
    }

    @Test public void weekendDayThatIsNotToday() {
        CalendarModel.Day sunday = model(usual(), at(19, 10, 0)).days.get(1); // 19. 12. je sobota, 20. neděle
        assertEquals("neděle", sunday.name);
        assertTrue(sunday.weekend);
        assertFalse(sunday.today);
    }

    @Test public void activeSegmentIsTheRunningOneOnlyToday() {
        assertEquals(Integer.valueOf(1), model(usual(), at(20, 13, 30)).days.get(0).activeSegment);
        assertNull(model(usual(), at(20, 10, 0)).days.get(0).activeSegment);
        assertNull(model(usual(), at(20, 13, 30)).days.get(1).activeSegment);
    }

    @Test public void activeSegmentChangesOnTheExactMinute() {
        assertNull(model(usual(), at(20, 12, 59)).days.get(0).activeSegment);
        assertEquals(Integer.valueOf(1), model(usual(), at(20, 13, 0)).days.get(0).activeSegment);
        assertEquals(Integer.valueOf(1), model(usual(), at(20, 14, 59)).days.get(0).activeSegment);
        assertNull(model(usual(), at(20, 15, 0)).days.get(0).activeSegment);
    }

    @Test public void chipsArePastActiveFutureAtAGivenMinute() {
        CalendarModel.Day today = model(usual(), at(20, 13, 30)).days.get(0);
        assertEquals("00:00–06:00", today.chips.get(0).label);
        assertEquals(CalendarModel.ChipState.PAST, today.chips.get(0).state);
        assertEquals(CalendarModel.ChipState.ACTIVE, today.chips.get(1).state);
        assertEquals(CalendarModel.ChipState.FUTURE, today.chips.get(2).state);
    }

    @Test public void chipChangesStateOnTheExactMinute() {
        assertEquals(CalendarModel.ChipState.FUTURE, model(usual(), at(20, 12, 59)).days.get(0).chips.get(1).state);
        assertEquals(CalendarModel.ChipState.ACTIVE, model(usual(), at(20, 13, 0)).days.get(0).chips.get(1).state);
        assertEquals(CalendarModel.ChipState.ACTIVE, model(usual(), at(20, 14, 59)).days.get(0).chips.get(1).state);
        assertEquals(CalendarModel.ChipState.PAST, model(usual(), at(20, 15, 0)).days.get(0).chips.get(1).state);
    }

    @Test public void chipsOfOtherDaysAreAlwaysFuture() {
        for (CalendarModel.Chip c : model(usual(), at(20, 23, 0)).days.get(1).chips) {
            assertEquals(CalendarModel.ChipState.FUTURE, c.state);
        }
    }

    @Test public void dailyTotalIsTheHoursOfLowTariff() {
        CalendarModel.Day today = model(usual(), at(20, 13, 30)).days.get(0);
        assertEquals("10 h", today.total);
        assertEquals(3, today.segments.size());
        assertEquals(0, today.segments.get(0).start);
        assertEquals(360, today.segments.get(0).end);
    }

    @Test public void dayWithoutLowTariff() {
        CalendarModel.Day today = model(quiet(), at(20, 10, 0)).days.get(0);
        assertEquals(1, today.chips.size());
        assertEquals("žádný NT", today.chips.get(0).label);
        assertEquals(CalendarModel.ChipState.NONE, today.chips.get(0).state);
        assertEquals("0 h", today.total);
    }

    @Test public void dayWithoutDataHasNoTotalNoSegmentsAndNoNowMarker() {
        CalendarModel m = model(gap(), at(19, 10, 0));
        assertEquals(3, m.days.size()); // 19., 20., 21.
        CalendarModel.Day today = m.days.get(0);
        assertTrue(today.today);
        assertNull(today.total);
        assertNull(today.activeSegment);
        assertTrue(today.segments.isEmpty());
        assertNull(today.nowMinute);
        assertEquals("chybí data", today.chips.get(0).label);
        assertEquals(CalendarModel.ChipState.MISSING, today.chips.get(0).state);
        assertNotNull(m.days.get(2).total);
    }

    @Test public void footSaysUntilWhenTheDataLasts() {
        assertEquals("Platí do úterý 22. 12. Pak sem znovu opište kód.", model(usual(), at(20, 10, 0)).footText);
    }

    // ------------------------------------------------------------------ odkud jsou časy a změny od ČEZ

    private static Set<LocalDate> changed(int... days) {
        Set<LocalDate> out = new TreeSet<>();
        for (int day : days) out.add(d(day));
        return out;
    }

    private static CalendarModel model(HdoSchedule s, LocalDateTime now, LocalDate downloadedOn, Set<LocalDate> changed) {
        return FIXTURE.model(s, now, downloadedOn, changed);
    }

    @Test public void sourceSaysWhenTheTimesWereDownloaded() {
        String plan = "Časy jsou plán ČEZ, tarif ve skutečnosti přepíná signál HDO v elektroměru.";
        assertEquals("Staženo dnes. " + plan, model(usual(), at(20, 10, 0), d(20), Collections.emptySet()).sourceText);
        assertEquals("Staženo včera. " + plan, model(usual(), at(20, 10, 0), d(19), Collections.emptySet()).sourceText);
        assertEquals("Staženo 18. 12. " + plan, model(usual(), at(20, 10, 0), d(18), Collections.emptySet()).sourceText);
    }

    /** Data stažená starší verzí aplikace den stažení nemají. */
    @Test public void sourceWithoutTheDownloadDay() {
        assertEquals("Časy jsou plán ČEZ, tarif ve skutečnosti přepíná signál HDO v elektroměru.",
                model(usual(), at(20, 10, 0)).sourceText);
        assertNull(model(null, at(20, 10, 0)).sourceText);
    }

    @Test public void noChangeNoNoticeNoChip() {
        CalendarModel m = model(usual(), at(20, 10, 0), d(20), Collections.emptySet());
        assertNull(m.statusNotice);
        for (CalendarModel.Day day : m.days) {
            for (CalendarModel.Chip c : day.chips) assertNotEquals(CalendarModel.ChipState.CHANGED, c.state);
        }
    }

    /** ČEZ změnil 21. a 22. 12.: karta to řekne a ty dny mají štítek „nové časy“ za úseky. */
    @Test public void changedDaysAreAnnouncedAndMarked() {
        CalendarModel m = model(usual(), at(20, 10, 0), d(20), changed(21, 22));
        assertEquals("ČEZ změnil vaše časy – nové platí od 21. 12.", m.statusNotice);
        assertTrue(m.days.get(0).chips.stream().noneMatch(c -> c.state == CalendarModel.ChipState.CHANGED));
        CalendarModel.Chip last = m.days.get(1).chips.get(m.days.get(1).chips.size() - 1);
        assertEquals("nové časy", last.label);
        assertEquals(CalendarModel.ChipState.CHANGED, last.state);
        assertEquals(CalendarModel.ChipState.CHANGED, m.days.get(2).chips.get(m.days.get(2).chips.size() - 1).state);
    }

    @Test public void changeFromTodaySaysToday() {
        CalendarModel m = model(usual(), at(20, 10, 0), d(20), changed(20));
        assertEquals("ČEZ změnil vaše časy – nové platí už dnes", m.statusNotice);
        assertEquals("nové časy", m.days.get(0).chips.get(m.days.get(0).chips.size() - 1).label);
    }

    /** Když první změněný den nastal, karta už nic neříká; zbylé změněné dny štítek mají dál. */
    @Test public void noticeEndsOnceTheChangeHasStarted() {
        CalendarModel m = model(usual(), at(21, 10, 0), d(20), changed(20, 22));
        assertNull(m.statusNotice);
        assertEquals("nové časy", m.days.get(1).chips.get(m.days.get(1).chips.size() - 1).label);
    }
}
