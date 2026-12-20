package cz.hdo.widget;

import static cz.hdo.widget.WidgetModel.Arrangement.MEDIUM;
import static cz.hdo.widget.WidgetModel.Arrangement.SMALL;
import static cz.hdo.widget.WidgetModel.Arrangement.WIDE;
import static org.junit.Assert.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;

/**
 * Co widget ukáže: rozložení podle šířky, texty, viditelnost a velikosti písma pro každý vzhled.
 * Stejné výstupy má demo/index.html.
 */
public class WidgetModelTest {

    private static LocalDate d(int day) { return LocalDate.of(2026, 12, day); }

    /** 30 s po celé minutě: zbývající čas se počítá od minuty na hodinách. */
    private static LocalDateTime at(int day, int h, int m) {
        return LocalDateTime.of(2026, 12, day, h, m, 30);
    }

    private static HdoSchedule schedule(String... dayThenTimes) {
        Map<LocalDate, String> m = new LinkedHashMap<>();
        for (int i = 0; i < dayThenTimes.length; i += 2) m.put(d(Integer.parseInt(dayThenTimes[i])), dayThenTimes[i + 1]);
        return new HdoSchedule(m);
    }

    /** 20. 12. s 11 krátkými úseky NT, 21. 12. klidný, pak data končí. */
    private static HdoSchedule busy() {
        return schedule("20", "00:00-02:00; 03:15-04:30; 06:30-07:15; 09:00-09:45; 11:30-12:30; 14:00-14:35;"
                        + " 15:30-16:15; 17:00-18:00; 19:15-19:45; 20:30-21:15; 22:30-24:00",
                "21", "00:00-06:00; 13:00-15:00");
    }

    /** Běžné dny 18.–22. 12.: NT 00:00–06:00, 13:00–15:00 a 20:00–22:00. */
    private static HdoSchedule usual() {
        String day = "00:00-06:00; 13:00-15:00; 20:00-22:00";
        return schedule("18", day, "19", day, "20", day, "21", day, "22", day);
    }

    /** Bez nezlomitelných znaků (U+2060 kolem pomlčky, U+00A0 v „+5 další“ a v datu). */
    private static String plain(String s) {
        return s == null ? null : s.replace("\u2060", "").replace('\u00A0', ' ');
    }

    private static WidgetModel classic(WidgetModel.Arrangement a, HdoSchedule s, LocalDateTime now) {
        return WidgetModel.of(WidgetStyle.CLASSIC, a, s, now);
    }

    /**
     * Šířky v dp, od kterých se rozložení vejde bez ořezu (změřeno v demu přes všechny scénáře a hodiny).
     * Užší widget dostane menší rozložení, ne oříznutý text.
     */
    @Test public void arrangementFollowsTheWidthEachLookNeeds() {
        // Barevný: 3×2 od 210 dp, širší rozložení nemá
        assertEquals(SMALL, WidgetModel.arrangement(WidgetStyle.CLASSIC, 180));
        assertEquals(SMALL, WidgetModel.arrangement(WidgetStyle.CLASSIC, 209));
        assertEquals(MEDIUM, WidgetModel.arrangement(WidgetStyle.CLASSIC, 210));
        assertEquals(MEDIUM, WidgetModel.arrangement(WidgetStyle.CLASSIC, 400));

        // Ciferník: kruh s textem vedle od 270 dp, větší text od 315 dp
        assertEquals(SMALL, WidgetModel.arrangement(WidgetStyle.DIAL, 269));
        assertEquals(MEDIUM, WidgetModel.arrangement(WidgetStyle.DIAL, 270));
        assertEquals(MEDIUM, WidgetModel.arrangement(WidgetStyle.DIAL, 314));
        assertEquals(WIDE, WidgetModel.arrangement(WidgetStyle.DIAL, 315));

        // Odpočet: od 265 dp
        assertEquals(SMALL, WidgetModel.arrangement(WidgetStyle.COUNTDOWN, 264));
        assertEquals(MEDIUM, WidgetModel.arrangement(WidgetStyle.COUNTDOWN, 265));
        assertEquals(MEDIUM, WidgetModel.arrangement(WidgetStyle.COUNTDOWN, 400));
    }

    @Test public void unknownWidthIsTheUsualThreeByTwo() {
        // spouštěč šířku neřekl (0): výchozí 3×2
        for (WidgetStyle look : WidgetStyle.values()) {
            assertEquals(look.name(), MEDIUM, WidgetModel.arrangement(look, 0));
        }
    }

    // ------------------------------------------------------------------ Barevný

    @Test public void classicLowShowsUntilWhenAndTheNextPeriods() {
        WidgetModel m = classic(MEDIUM, usual(), at(19, 14, 0));
        assertEquals(WidgetModel.Tone.LOW, m.tone);
        assertEquals("NÍZKÝ TARIF", m.title);
        assertEquals("do 15:00", m.headline);
        assertEquals(19f, m.headlineSp, 0f);
        assertTrue("čas přepnutí polotučně", m.headlineStrong);
        assertEquals("Další NT: 20:00–22:00", plain(m.list));
        assertTrue(m.dayBar);
        assertNull(m.warning);
    }

    @Test public void classicHighNamesTheNextLowPeriodOnce() {
        WidgetModel m = classic(MEDIUM, busy(), at(20, 10, 5));
        assertEquals(WidgetModel.Tone.HIGH, m.tone);
        assertEquals("Vysoký tarif", m.title);
        assertEquals("NT 11:30–12:30", plain(m.headline));
        assertEquals("Pak NT: 14:00–14:35, 15:30–16:15, +4 další", plain(m.list));
        // 2×2: méně úseků, ať se „+N další“ vejde do dvou řádků
        assertEquals("Pak NT: 14:00–14:35, +5 další", plain(classic(SMALL, busy(), at(20, 10, 5)).list));
        // úsek se nezalomí uprostřed
        assertTrue(m.headline.contains("11:30\u2060–\u206012:30"));
    }

    @Test public void classicSmallMovesTomorrowsTimesDown() {
        // 2×2 večer před NT přes půlnoc: „NT zítra 00:00–06:00“ by se při 19sp zalomilo
        HdoSchedule s = schedule("20", "13:00-15:00", "21", "00:00-06:00; 13:00-15:30; 20:00-22:00");
        WidgetModel small = classic(SMALL, s, at(20, 22, 5));
        assertEquals("NT zítra", small.headline);
        assertEquals("00:00–06:00, 13:00–15:30, +1 další", plain(small.list));
        WidgetModel medium = classic(MEDIUM, s, at(20, 22, 5));
        assertEquals("NT zítra 00:00–06:00", plain(medium.headline));
        assertEquals("Pak NT: 13:00–15:30, 20:00–22:00", plain(medium.list));
    }

    @Test public void classicDataEndingWarnsOnce() {
        // poslední den dat, po posledním úseku: tarif se už nepřepne, data končí o půlnoci
        WidgetModel m = classic(SMALL, busy(), at(21, 16, 0));
        assertEquals("Vysoký tarif", m.title);
        assertEquals("do půlnoci", m.headline);
        assertEquals("⚠ Data jen do 21. 12. – klepněte a obnovte", plain(m.warning));
        assertNull("varování nahradí řádek s úseky", m.list);
    }

    @Test public void classicWithoutTodaySaysWhatHappenedWhatToDoAndContext() {
        WidgetModel m = classic(MEDIUM, busy(), at(23, 10, 0));
        assertEquals(WidgetModel.Tone.WARNING, m.tone);
        assertEquals("Časy vypršely", m.title);
        assertEquals("Klepněte a obnovte", plain(m.headline));
        assertEquals(16f, m.headlineSp, 0f);
        assertFalse(m.headlineStrong);
        assertEquals("Platily do 21. 12.", plain(m.list));
        assertTrue("kontext s odstupem", m.gapAboveList);
        assertFalse(m.dayBar);

        WidgetModel none = classic(MEDIUM, null, at(23, 10, 0));
        assertEquals(WidgetModel.Tone.NEUTRAL, none.tone);
        assertEquals("Bez časů NT", none.title);
        assertEquals("Klepněte a stáhněte je", none.headline);
        assertEquals("Stačí EAN z vyúčtování", none.list);
    }

    // ------------------------------------------------------------------ Ciferník

    private static WidgetModel dial(WidgetModel.Arrangement a, HdoSchedule s, LocalDateTime now) {
        return WidgetModel.of(WidgetStyle.DIAL, a, s, now);
    }

    @Test public void dialShowsTheSwitchInTheRingAndTheTariffOnlyInTheChip() {
        WidgetModel m = dial(MEDIUM, usual(), at(19, 14, 0));
        assertEquals(WidgetModel.Tone.LOW, m.tone);
        assertEquals("Nízký tarif", m.title);
        assertEquals("do", m.ringLabel);
        assertEquals("15:00", m.ringTime);
        assertEquals("ještě 1 h", m.headline);
        assertEquals("další", m.listHeading);
        assertEquals("20:00–22:00", plain(m.list));
        assertEquals(15f, m.headlineSp, 0f);
        assertEquals(12f, m.listSp, 0f);
        assertTrue("úseky dne na kruhu", m.dayBar);
        assertNull(m.warning);
    }

    @Test public void dialListsAtMostTwoUpcomingPeriods() {
        WidgetModel m = dial(MEDIUM, busy(), at(20, 10, 5));
        assertEquals("VT, kruh ukazuje začátek NT", "11:30", m.ringTime);
        assertEquals("11:30–12:30\n14:00–14:35\n+5 další", plain(m.list));
    }

    @Test public void dialRingNamesTheDayOfTheSwitch() {
        // 23:00 na NT, ten běží přes půlnoc až do 06:00 zítra
        WidgetModel m = dial(MEDIUM, busy(), at(20, 23, 0));
        assertEquals("do zítra", m.ringLabel);
        assertEquals("06:00", m.ringTime);
        assertEquals("ještě 7 h", m.headline);
        // přepnutí o půlnoci je „24:00“ dnes, ne „00:00“
        m = dial(MEDIUM, schedule("20", "22:00-24:00", "21", "06:00-08:00"), at(20, 22, 30));
        assertEquals("do", m.ringLabel);
        assertEquals("24:00", m.ringTime);
    }

    @Test public void dialWideHasLargerText() {
        WidgetModel m = dial(WIDE, usual(), at(19, 14, 0));
        assertEquals(20f, m.headlineSp, 0f);
        assertEquals(13f, m.listSp, 0f);
    }

    @Test public void dialSmallNamesTheTariffInTheRing() {
        WidgetModel m = dial(SMALL, busy(), at(20, 10, 5));
        assertNull("2×2 nemá štítek", m.title);
        assertNull(m.list);
        assertEquals("VT do", m.ringLabel);
        assertEquals(11f, m.ringLabelSp, 0f);
        assertEquals("ještě 1 h 25 min", m.headline);
        assertEquals(13f, m.headlineSp, 0f);
        // delší popisek menším písmem
        WidgetModel night = dial(SMALL, busy(), at(20, 23, 0));
        assertEquals("NT do zítra", night.ringLabel);
        assertEquals(9f, night.ringLabelSp, 0f);
    }

    @Test public void dialDataEndingWarnsOnce() {
        // po posledním úseku dat: kruh „do 24:00“, varování jednou a bez „data do“
        WidgetModel m = dial(MEDIUM, busy(), at(21, 16, 0));
        assertEquals("do", m.ringLabel);
        assertEquals("24:00", m.ringTime);
        assertEquals("⚠ Data jen do 21. 12.", plain(m.warning));
        WidgetModel small = dial(SMALL, busy(), at(21, 16, 0));
        assertEquals("VT do", small.ringLabel);
        assertEquals("⚠ Data jen do 21. 12.", plain(small.headline));
        assertTrue(small.headlineWarning);
        // před posledním úsekem: jen nejbližší úsek a varování
        WidgetModel morning = dial(MEDIUM, busy(), at(21, 7, 0));
        assertEquals("13:00–15:00", plain(morning.list));
        assertEquals("⚠ Data jen do 21. 12.", plain(morning.warning));
    }

    @Test public void dialWithoutToday() {
        WidgetModel m = dial(MEDIUM, busy(), at(23, 10, 0));
        assertEquals(WidgetModel.Tone.WARNING, m.tone);
        assertEquals("Časy vypršely", m.title);
        assertFalse("prázdný kruh", m.dayBar);
        assertEquals("HDO", m.ringLabel);
        assertEquals("–", m.ringTime);
        assertEquals("Klepněte a obnovte", plain(m.headline));
        assertEquals("Platily do 21. 12.", plain(m.list));
        // štítek je úzký: „Dnes chybí časy“ by se nevešlo
        assertEquals("Chybí časy", dial(MEDIUM, schedule("21", "00:00-06:00"), at(20, 10, 0)).title);
        // 2×2 bez štítku: celá věta
        assertEquals("Časy vypršely – klepněte a obnovte", plain(dial(SMALL, busy(), at(23, 10, 0)).headline));
        assertEquals("Bez časů NT – klepněte a stáhněte je", dial(SMALL, null, at(23, 10, 0)).headline);
        // štítek je oranžový i bez stažených dat (tmavá karta nemá neutrální štítek)
        assertEquals(WidgetModel.Tone.WARNING, dial(MEDIUM, null, at(23, 10, 0)).tone);
    }

    // ------------------------------------------------------------------ Odpočet

    private static WidgetModel countdown(WidgetModel.Arrangement a, HdoSchedule s, LocalDateTime now) {
        return WidgetModel.of(WidgetStyle.COUNTDOWN, a, s, now);
    }

    @Test public void countdownShowsTimeLeftThenTheSwitch() {
        WidgetModel m = countdown(MEDIUM, busy(), at(20, 10, 5));
        assertEquals(WidgetModel.Tone.HIGH, m.tone);
        assertEquals("Vysoký tarif", m.title);
        assertEquals("ještě ", m.headlinePrefix);
        assertEquals("1 h 25 min", m.headline);
        assertEquals(30f, m.headlineSp, 0f);
        assertEquals(15f, m.headlinePrefixSp, 0f);
        assertEquals("do 11:30", m.sub);
        assertEquals(13f, m.subSp, 0f);
        assertTrue(m.dayBar);
        assertTrue(m.axis);
        assertNull(m.warning);
    }

    @Test public void countdownTimeLeftCountsFromTheMinuteOnTheClock() {
        // 10:05:59 ukazují hodiny jako 10:05: do 11:30 zbývá 1 h 25 min, ne 1 h 24 min
        LocalDateTime late = LocalDateTime.of(2026, 12, 20, 10, 5, 59);
        assertEquals("1 h 25 min", countdown(MEDIUM, busy(), late).headline);
        assertEquals("ještě 1 h 25 min", dial(MEDIUM, busy(), late).headline);
    }

    @Test public void countdownCornerShowsTheNextLowPeriodOnlyDuringLowTariff() {
        // NT: odpočet míří na konec NT, roh řekne, kdy je další
        assertEquals("další NT 14:00–14:35", plain(countdown(MEDIUM, busy(), at(20, 12, 0)).corner));
        assertEquals("zítra NT 00:00–06:00", plain(countdown(MEDIUM, busy(), at(20, 23, 0)).corner));
        // VT: odpočet už míří na další NT, roh by ho opakoval
        assertNull(countdown(MEDIUM, busy(), at(20, 10, 5)).corner);
        // data končí: přednost má varování
        assertNull(countdown(MEDIUM, busy(), at(21, 3, 0)).corner);
        // 2×2: není místo
        assertNull(countdown(SMALL, busy(), at(20, 12, 0)).corner);
    }

    @Test public void countdownSmallIsCompact() {
        WidgetModel m = countdown(SMALL, busy(), at(20, 12, 0));
        assertEquals(22f, m.headlineSp, 0f);
        assertEquals("„ještě 11 h 45 min“ se vejde na řádek", 13f, m.headlinePrefixSp, 0f);
        assertEquals(12f, m.subSp, 0f);
        assertFalse("osa hodin se do 2×2 nevejde", m.axis);
        assertTrue(m.dayBar);
    }

    @Test public void countdownDataEndingWarnsOnce() {
        // po posledním úseku dat: žádné „dál chybí data“ pod odpočtem, jen jedno varování
        WidgetModel m = countdown(MEDIUM, busy(), at(21, 16, 0));
        assertEquals("8 h", m.headline);
        assertNull(m.sub);
        assertFalse(m.axis);
        assertEquals("⚠ Data jen do 21. 12. – klepněte a obnovte", plain(m.warning));
        // dokud se ještě přepne, řekne kdy
        assertEquals("do 15:00", countdown(MEDIUM, busy(), at(21, 14, 0)).sub);
    }

    @Test public void countdownWithoutToday() {
        WidgetModel m = countdown(MEDIUM, busy(), at(23, 10, 0));
        assertEquals(WidgetModel.Tone.WARNING, m.tone);
        assertEquals("Časy vypršely", m.title);
        assertNull(m.headlinePrefix);
        assertEquals("Obnovte časy", m.headline);
        assertNull(m.sub);
        assertEquals("Platily do 21. 12.", plain(m.list));
        assertFalse(m.dayBar);
        assertFalse(m.axis);
        assertEquals("Stáhněte časy", countdown(MEDIUM, null, at(23, 10, 0)).headline);
    }

    // ------------------------------------------------------------------ všechny vzhledy

    @Test public void everyLookUsesTheSameNoDataWords() {
        HdoSchedule gap = schedule("18", "00:00-06:00", "21", "00:00-06:00");
        for (WidgetStyle look : WidgetStyle.values()) {
            WidgetModel expired = WidgetModel.of(look, MEDIUM, busy(), at(23, 10, 0));
            assertEquals(look.name(), "Časy vypršely", expired.title);
            assertEquals(look.name(), "Platily do 21. 12.", plain(expired.list));

            WidgetModel none = WidgetModel.of(look, MEDIUM, null, at(23, 10, 0));
            assertEquals(look.name(), "Bez časů NT", none.title);
            assertEquals(look.name(), "Stačí EAN z vyúčtování", none.list);

            WidgetModel missing = WidgetModel.of(look, MEDIUM, gap, at(19, 10, 0));
            assertTrue(look.name(), missing.title.endsWith("hybí časy"));
            assertEquals(look.name(), "Další jsou až od 21. 12.", plain(missing.list));
        }
    }

    @Test public void datesInWidgetTextDoNotBreak() {
        assertEquals("Platily do 21.\u00A012.", classic(MEDIUM, busy(), at(23, 10, 0)).list);
    }
}
