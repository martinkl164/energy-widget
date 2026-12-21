package cz.hdo.widget;

import static cz.hdo.widget.WidgetModel.Form.MEDIUM_COMPACT;
import static cz.hdo.widget.WidgetModel.Form.MEDIUM_TALL;
import static cz.hdo.widget.WidgetModel.Form.SMALL_COMPACT;
import static cz.hdo.widget.WidgetModel.Form.SMALL_TALL;
import static cz.hdo.widget.WidgetModel.Form.WIDE_COMPACT;
import static cz.hdo.widget.WidgetModel.Form.WIDE_TALL;
import static org.junit.Assert.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.AfterClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;

/**
 * Co widget ukáže: tvar podle šířky a výšky, texty, viditelnost a velikosti písma pro každý vzhled.
 * Stejné výstupy má demo/index.html.
 */
public class WidgetModelTest {

    private static LocalDate d(int day) { return LocalDate.of(2026, 12, day); }

    /** 30 s po celé minutě: zbývající čas se počítá od minuty na hodinách. */
    private static LocalDateTime at(int day, int h, int m) {
        return LocalDateTime.of(2026, 12, day, h, m, 30);
    }

    // ------------------------------------------------------------------ zlatý soubor pro demo

    /**
     * Každý scénář těchto testů (vstup a všechna pole modelu) jde do app/src/test/fixtures/widget-model.json;
     * {@code node tools/check_demo.mjs} pak ověří, že demo/index.html dá totéž.
     */
    private static final GoldenFixture FIXTURE = new GoldenFixture("widget-model.json", WidgetModelTest.class);
    @Rule public final TestRule countsTests = FIXTURE.counter();

    private static final DateTimeFormatter NOW_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    private static final Map<String, Map<String, String>> SCHEDULES = new TreeMap<>();
    private static final Map<HdoSchedule, String> SCHEDULE_NAMES = new IdentityHashMap<>();
    private static final Map<String, Object> FORMS = new TreeMap<>();
    private static final Map<String, Object> SCENARIOS = new TreeMap<>();

    /** Rozvrh pod jménem, pod kterým ho najde zlatý soubor; stejné jméno musí mít stejné časy. */
    private static HdoSchedule schedule(String name, String... dayThenTimes) {
        Map<LocalDate, String> m = new LinkedHashMap<>();
        Map<String, String> byIsoDate = new LinkedHashMap<>();
        for (int i = 0; i < dayThenTimes.length; i += 2) {
            LocalDate day = d(Integer.parseInt(dayThenTimes[i]));
            m.put(day, dayThenTimes[i + 1]);
            byIsoDate.put(day.toString(), dayThenTimes[i + 1]);
        }
        Map<String, String> before = SCHEDULES.putIfAbsent(name, byIsoDate);
        if (before != null && !before.equals(byIsoDate)) throw new IllegalArgumentException("Rozvrh " + name + " už má jiné časy");
        HdoSchedule s = new HdoSchedule(m);
        SCHEDULE_NAMES.put(s, name);
        return s;
    }

    /** {@link WidgetModel#of}, zapsané do zlatého souboru. */
    private static WidgetModel model(WidgetStyle look, WidgetModel.Form f, HdoSchedule s, LocalDateTime now) {
        WidgetModel m = WidgetModel.of(look, f, s, now);
        String schedule = s == null ? null : SCHEDULE_NAMES.get(s);
        if (s != null && schedule == null) throw new IllegalArgumentException("Rozvrh bez jména: použijte schedule(name, …)");
        Map<String, Object> scenario = new LinkedHashMap<>();
        scenario.put("look", look);
        scenario.put("form", f);
        scenario.put("schedule", schedule);
        scenario.put("now", NOW_FORMAT.format(now));
        scenario.put("model", shownFields(m));
        SCENARIOS.put(look + " " + f + " " + schedule + " " + NOW_FORMAT.format(now), scenario);
        return m;
    }

    /** {@link WidgetModel#form}, zapsané do zlatého souboru. */
    private static WidgetModel.Form form(WidgetStyle look, int widthDp, int heightDp) {
        return form(look, widthDp, heightDp, 1f);
    }

    private static WidgetModel.Form form(WidgetStyle look, int widthDp, int heightDp, float fontScale) {
        WidgetModel.Form f = WidgetModel.form(look, widthDp, heightDp, fontScale);
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("look", look);
        entry.put("widthDp", widthDp);
        entry.put("heightDp", heightDp);
        entry.put("fontScale", fontScale);
        entry.put("form", f);
        FORMS.put(look + " " + widthDp + " " + heightDp + " " + fontScale, entry);
        return f;
    }

    /** Pole, která čte vykreslení (všechna kromě vstupů look a form), s výchozí hodnotou jejich typu. */
    private static Map<String, Object> modelFields() {
        Map<String, Object> fields = new LinkedHashMap<>();
        for (Field field : WidgetModel.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers()) || field.isSynthetic()) continue;
            Class<?> t = field.getType();
            fields.put(field.getName(), t == boolean.class ? Boolean.FALSE : t.isPrimitive() ? (Object) 0 : null);
        }
        return fields;
    }

    /** Pole modelu bez výchozích hodnot (null, false, 0), ať je soubor krátký. */
    private static Map<String, Object> shownFields(WidgetModel m) {
        Map<String, Object> shown = new LinkedHashMap<>();
        try {
            for (String name : modelFields().keySet()) {
                Field field = WidgetModel.class.getDeclaredField(name);
                field.setAccessible(true);
                Object v = field.get(m);
                boolean isDefault = v == null || Boolean.FALSE.equals(v) || v instanceof Number && ((Number) v).doubleValue() == 0;
                if (!isDefault) shown.put(name, v);
            }
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        return shown;
    }

    @AfterClass public static void writeFixture() throws IOException {
        Map<String, Object> content = new LinkedHashMap<>();
        content.put("about", "Vytváří WidgetModelTest (./gradlew testDebugUnitTest), neupravovat ručně. "
                + "demo/index.html musí dát totéž: node tools/check_demo.mjs");
        content.put("fields", modelFields());
        content.put("schedules", SCHEDULES);
        content.put("forms", new ArrayList<>(FORMS.values()));
        content.put("scenarios", new ArrayList<>(SCENARIOS.values()));
        FIXTURE.writeIfAllRan(content);
    }

    /** 18. a 21. 12. s daty, 19. a 20. bez: dnes chybí časy, další jsou až od 21. */
    private static HdoSchedule gap() {
        return schedule("gap", "18", "00:00-06:00", "21", "00:00-06:00");
    }

    /** 20. 12. s 11 krátkými úseky NT, 21. 12. klidný, pak data končí. */
    private static HdoSchedule busy() {
        return schedule("busy", "20", "00:00-02:00; 03:15-04:30; 06:30-07:15; 09:00-09:45; 11:30-12:30; 14:00-14:35;"
                        + " 15:30-16:15; 17:00-18:00; 19:15-19:45; 20:30-21:15; 22:30-24:00",
                "21", "00:00-06:00; 13:00-15:00");
    }

    /** Běžné dny 18.–22. 12.: NT 00:00–06:00, 13:00–15:00 a 20:00–22:00. */
    private static HdoSchedule usual() {
        String day = "00:00-06:00; 13:00-15:00; 20:00-22:00";
        return schedule("usual", "18", day, "19", day, "20", day, "21", day, "22", day);
    }

    /** Bez nezlomitelných znaků (U+2060 kolem pomlčky, U+00A0 v „+5 další“ a v datu). */
    private static String plain(String s) {
        return s == null ? null : s.replace("\u2060", "").replace('\u00A0', ' ');
    }

    private static WidgetModel classic(WidgetModel.Form f, HdoSchedule s, LocalDateTime now) {
        return model(WidgetStyle.CLASSIC, f, s, now);
    }

    /**
     * Šířky v dp, od kterých se tvar vejde bez ořezu (změřeno v demu přes všechny scénáře a hodiny).
     * Užší widget dostane menší tvar, ne oříznutý text. Nízký widget (150 dp) je nízký tvar.
     */
    @Test public void formFollowsTheWidthEachLookNeeds() {
        // Barevný: 3×2 od 210 dp, 4×2 od 300 dp
        assertEquals(SMALL_COMPACT, form(WidgetStyle.CLASSIC, 180, 150));
        assertEquals(SMALL_COMPACT, form(WidgetStyle.CLASSIC, 209, 150));
        assertEquals(MEDIUM_COMPACT, form(WidgetStyle.CLASSIC, 210, 150));
        assertEquals(MEDIUM_COMPACT, form(WidgetStyle.CLASSIC, 299, 150));
        assertEquals(WIDE_COMPACT, form(WidgetStyle.CLASSIC, 300, 150));

        // Ciferník: kruh s textem vedle od 270 dp, větší text od 315 dp
        assertEquals(SMALL_COMPACT, form(WidgetStyle.DIAL, 269, 150));
        assertEquals(MEDIUM_COMPACT, form(WidgetStyle.DIAL, 270, 150));
        assertEquals(MEDIUM_COMPACT, form(WidgetStyle.DIAL, 314, 150));
        assertEquals(WIDE_COMPACT, form(WidgetStyle.DIAL, 315, 150));

        // Odpočet: 3×2 od 265 dp, 4×2 od 300 dp
        assertEquals(SMALL_COMPACT, form(WidgetStyle.COUNTDOWN, 264, 150));
        assertEquals(MEDIUM_COMPACT, form(WidgetStyle.COUNTDOWN, 265, 150));
        assertEquals(MEDIUM_COMPACT, form(WidgetStyle.COUNTDOWN, 299, 150));
        assertEquals(WIDE_COMPACT, form(WidgetStyle.COUNTDOWN, 300, 150));
    }

    @Test public void formIsTallFrom165Dp() {
        for (WidgetStyle look : WidgetStyle.values()) {
            assertEquals(look.name(), MEDIUM_COMPACT, form(look, 290, 164));
            assertEquals(look.name(), MEDIUM_TALL, form(look, 290, 165));
            assertEquals(look.name(), SMALL_TALL, form(look, 172, 165));
        }
    }

    @Test public void oneUiFourByTwoGetsTheWideTallFormInEveryLook() {
        for (WidgetStyle look : WidgetStyle.values()) {
            // Samsung S25 Ultra, One UI: 4×2 je asi 340 × 183 dp
            assertEquals(look.name(), WIDE_TALL, form(look, 340, 183));
            // 4×3 a větší: taky vysoký tvar, nic se neořízne
            assertEquals(look.name(), WIDE_TALL, form(look, 340, 280));
        }
        // Pixel launcher: 3×2 s nízkými buňkami zůstává jako v 1.4.0
        assertEquals(MEDIUM_COMPACT, form(WidgetStyle.CLASSIC, 280, 120));
        assertEquals(MEDIUM_COMPACT, form(WidgetStyle.DIAL, 280, 120));
        assertEquals(MEDIUM_COMPACT, form(WidgetStyle.COUNTDOWN, 280, 120));
    }

    @Test public void unknownSizeIsTheUsualThreeByTwo() {
        // spouštěč rozměry neřekl (0): výchozí 3×2, nízký
        for (WidgetStyle look : WidgetStyle.values()) {
            assertEquals(look.name(), MEDIUM_COMPACT, form(look, 0, 0));
            assertEquals(look.name(), MEDIUM_TALL, form(look, 0, 183));
            assertEquals(look.name(), WIDE_COMPACT, form(look, 340, 0));
        }
    }

    @Test public void largeSystemFontGetsTheSmallerFormThatFits() {
        // 130 %: 340 × 183 dp se počítá jako 262 × 141, tak dostane nízký tvar (vysoký by se zalomil a přetekl)
        assertEquals(MEDIUM_COMPACT, form(WidgetStyle.CLASSIC, 340, 183, 1.3f));
        assertEquals(SMALL_COMPACT, form(WidgetStyle.DIAL, 340, 183, 1.3f));
        assertEquals(SMALL_COMPACT, form(WidgetStyle.COUNTDOWN, 340, 183, 1.3f));
        // menší písmo tvar nezvětší: kruh a pruh jsou v dp
        assertEquals(MEDIUM_COMPACT, form(WidgetStyle.CLASSIC, 290, 150, 0.85f));
        assertEquals(WIDE_TALL, form(WidgetStyle.CLASSIC, 340, 183, 1f));
    }

    // ------------------------------------------------------------------ Barevný

    @Test public void classicLowShowsUntilWhenAndTheNextPeriods() {
        WidgetModel m = classic(MEDIUM_COMPACT, usual(), at(19, 14, 0));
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
        WidgetModel m = classic(MEDIUM_COMPACT, busy(), at(20, 10, 5));
        assertEquals(WidgetModel.Tone.HIGH, m.tone);
        assertEquals("Vysoký tarif", m.title);
        assertEquals("NT 11:30–12:30", plain(m.headline));
        assertEquals("Pak NT: 14:00–14:35, 15:30–16:15, +4 další", plain(m.list));
        // 2×2: méně úseků, ať se „+N další“ vejde do dvou řádků
        assertEquals("Pak NT: 14:00–14:35, +5 další", plain(classic(SMALL_COMPACT, busy(), at(20, 10, 5)).list));
        // úsek se nezalomí uprostřed
        assertTrue(m.headline.contains("11:30\u2060–\u206012:30"));
    }

    @Test public void classicSmallMovesTomorrowsTimesDown() {
        // 2×2 večer před NT přes půlnoc: „NT zítra 00:00–06:00“ by se při 19sp zalomilo
        HdoSchedule s = schedule("ntFromMidnightTomorrow", "20", "13:00-15:00", "21", "00:00-06:00; 13:00-15:30; 20:00-22:00");
        WidgetModel small = classic(SMALL_COMPACT, s, at(20, 22, 5));
        assertEquals("NT zítra", small.headline);
        assertEquals("00:00–06:00, 13:00–15:30, +1 další", plain(small.list));
        WidgetModel medium = classic(MEDIUM_COMPACT, s, at(20, 22, 5));
        assertEquals("NT zítra 00:00–06:00", plain(medium.headline));
        assertEquals("Pak NT: 13:00–15:30, 20:00–22:00", plain(medium.list));
    }

    @Test public void classicSaysWhenNoMoreLowTariffIsComing() {
        // VT, dnes už jen jeden úsek NT: nadpis ho řekne, dole není co dodat
        assertEquals("Pak už dnes žádný NT", classic(MEDIUM_COMPACT, usual(), at(19, 16, 0)).list);
        // VT večer, zítra jediný úsek
        HdoSchedule oneTomorrow = schedule("oneNtTomorrow", "20", "00:00-06:00", "21", "13:00-15:00", "22", "13:00-15:00");
        WidgetModel m = classic(MEDIUM_COMPACT, oneTomorrow, at(20, 22, 0));
        assertEquals("NT zítra 13:00–15:00", plain(m.headline));
        assertEquals("Zítra už žádný další NT", m.list);
        // zítřek bez NT (data na něj jsou): dnes ani zítra nic
        HdoSchedule noNtTomorrow = schedule("noNtTomorrow", "20", "00:00-06:00", "21", "", "22", "00:00-06:00");
        assertEquals("Dnes už žádný NT", classic(MEDIUM_COMPACT, noNtTomorrow, at(20, 10, 0)).list);
    }

    @Test public void classicDataEndingWarnsOnce() {
        // poslední den dat, po posledním úseku: tarif se už nepřepne, data končí o půlnoci
        WidgetModel m = classic(SMALL_COMPACT, busy(), at(21, 16, 0));
        assertEquals("Vysoký tarif", m.title);
        assertEquals("do půlnoci", m.headline);
        assertEquals("⚠ Data jen do 21. 12. – klepněte a obnovte", plain(m.warning));
        assertNull("varování nahradí řádek s úseky", m.list);
    }

    @Test public void classicWithoutTodaySaysWhatHappenedWhatToDoAndContext() {
        WidgetModel m = classic(MEDIUM_COMPACT, busy(), at(23, 10, 0));
        assertEquals(WidgetModel.Tone.WARNING, m.tone);
        assertEquals("Časy vypršely", m.title);
        assertEquals("Klepněte a obnovte", plain(m.headline));
        assertEquals(16f, m.headlineSp, 0f);
        assertFalse(m.headlineStrong);
        assertEquals("Platily do 21. 12.", plain(m.list));
        assertTrue("kontext s odstupem", m.gapAboveList);
        assertFalse(m.dayBar);

        WidgetModel none = classic(MEDIUM_COMPACT, null, at(23, 10, 0));
        assertEquals(WidgetModel.Tone.NEUTRAL, none.tone);
        assertEquals("Bez časů NT", none.title);
        assertEquals("Klepněte a stáhněte je", none.headline);
        assertEquals("Stačí EAN z vyúčtování", none.list);
    }

    // ------------------------------------------------------------------ Ciferník

    private static WidgetModel dial(WidgetModel.Form f, HdoSchedule s, LocalDateTime now) {
        return model(WidgetStyle.DIAL, f, s, now);
    }

    @Test public void dialShowsTheSwitchInTheRingAndTheTariffOnlyInTheChip() {
        WidgetModel m = dial(MEDIUM_COMPACT, usual(), at(19, 14, 0));
        assertEquals(WidgetModel.Tone.LOW, m.tone);
        assertEquals("Nízký tarif", m.title);
        assertEquals("do", m.ringLabel);
        assertEquals("15:00", m.ringTime);
        assertEquals("ještě 1 h", plain(m.headline));
        assertEquals("další", m.listHeading);
        assertEquals("20:00–22:00", plain(m.list));
        assertEquals(15f, m.headlineSp, 0f);
        assertEquals(12f, m.listSp, 0f);
        assertTrue("úseky dne na kruhu", m.dayBar);
        assertNull(m.warning);
    }

    @Test public void dialListsAtMostTwoUpcomingPeriods() {
        WidgetModel m = dial(MEDIUM_COMPACT, busy(), at(20, 10, 5));
        assertEquals("VT, kruh ukazuje začátek NT", "11:30", m.ringTime);
        assertEquals("11:30–12:30\n14:00–14:35\n+5 další", plain(m.list));
    }

    @Test public void dialRingNamesTheDayOfTheSwitch() {
        // 23:00 na NT, ten běží přes půlnoc až do 06:00 zítra
        WidgetModel m = dial(MEDIUM_COMPACT, busy(), at(20, 23, 0));
        assertEquals("do zítra", m.ringLabel);
        assertEquals("06:00", m.ringTime);
        assertEquals("ještě 7 h", plain(m.headline));
        // přepnutí o půlnoci je „24:00“ dnes, ne „00:00“
        m = dial(MEDIUM_COMPACT, schedule("ntUntilMidnight", "20", "22:00-24:00", "21", "06:00-08:00"), at(20, 22, 30));
        assertEquals("do", m.ringLabel);
        assertEquals("24:00", m.ringTime);
    }

    @Test public void dialWideHasLargerText() {
        // 1.4.0 mělo 20 a 13 sp: čtyři řádky úseků pak při 150 dp přetekly kartu (změřeno v demu)
        WidgetModel m = dial(WIDE_COMPACT, usual(), at(19, 14, 0));
        assertEquals(18f, m.headlineSp, 0f);
        assertEquals(12f, m.listSp, 0f);
    }

    @Test public void dialSmallNamesTheTariffInTheRing() {
        WidgetModel m = dial(SMALL_COMPACT, busy(), at(20, 10, 5));
        assertNull("2×2 nemá štítek", m.title);
        assertNull(m.list);
        assertEquals("VT do", m.ringLabel);
        assertEquals(11f, m.ringLabelSp, 0f);
        assertEquals("ještě 1 h 25 min", plain(m.headline));
        assertEquals(13f, m.headlineSp, 0f);
        // delší popisek menším písmem
        WidgetModel night = dial(SMALL_COMPACT, busy(), at(20, 23, 0));
        assertEquals("NT do zítra", night.ringLabel);
        assertEquals(9f, night.ringLabelSp, 0f);
    }

    @Test public void dialDataEndingWarnsOnce() {
        // po posledním úseku dat: kruh „do 24:00“, varování jednou a bez „data do“
        WidgetModel m = dial(MEDIUM_COMPACT, busy(), at(21, 16, 0));
        assertEquals("do", m.ringLabel);
        assertEquals("24:00", m.ringTime);
        assertEquals("⚠ Data jen do 21. 12.", plain(m.warning));
        WidgetModel small = dial(SMALL_COMPACT, busy(), at(21, 16, 0));
        assertEquals("VT do", small.ringLabel);
        assertEquals("⚠ Data jen do 21. 12.", plain(small.headline));
        assertTrue(small.headlineWarning);
        // před posledním úsekem: jen nejbližší úsek a varování
        WidgetModel morning = dial(MEDIUM_COMPACT, busy(), at(21, 7, 0));
        assertEquals("13:00–15:00", plain(morning.list));
        assertEquals("⚠ Data jen do 21. 12.", plain(morning.warning));
    }

    @Test public void dialWithoutToday() {
        WidgetModel m = dial(MEDIUM_COMPACT, busy(), at(23, 10, 0));
        assertEquals(WidgetModel.Tone.WARNING, m.tone);
        assertEquals("Časy vypršely", m.title);
        assertFalse("prázdný kruh", m.dayBar);
        assertEquals("HDO", m.ringLabel);
        assertEquals("–", m.ringTime);
        assertEquals("Klepněte a obnovte", plain(m.headline));
        assertEquals("Platily do 21. 12.", plain(m.list));
        // štítek je úzký: „Dnes chybí časy“ by se nevešlo
        assertEquals("Chybí časy", dial(MEDIUM_COMPACT, schedule("onlyTomorrow", "21", "00:00-06:00"), at(20, 10, 0)).title);
        // 2×2 bez štítku: celá věta
        assertEquals("Časy vypršely – klepněte a obnovte", plain(dial(SMALL_COMPACT, busy(), at(23, 10, 0)).headline));
        assertEquals("Bez časů NT – klepněte a stáhněte je", dial(SMALL_COMPACT, null, at(23, 10, 0)).headline);
        // štítek je oranžový i bez stažených dat (tmavá karta nemá neutrální štítek)
        assertEquals(WidgetModel.Tone.WARNING, dial(MEDIUM_COMPACT, null, at(23, 10, 0)).tone);
    }

    // ------------------------------------------------------------------ Odpočet

    private static WidgetModel countdown(WidgetModel.Form f, HdoSchedule s, LocalDateTime now) {
        return model(WidgetStyle.COUNTDOWN, f, s, now);
    }

    @Test public void countdownShowsTimeLeftThenTheSwitch() {
        WidgetModel m = countdown(MEDIUM_COMPACT, busy(), at(20, 10, 5));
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
        assertEquals("1 h 25 min", countdown(MEDIUM_COMPACT, busy(), late).headline);
        assertEquals("ještě 1 h 25 min", plain(dial(MEDIUM_COMPACT, busy(), late).headline));
    }

    @Test public void countdownCornerShowsTheNextLowPeriodOnlyDuringLowTariff() {
        // NT: odpočet míří na konec NT, roh řekne, kdy je další
        assertEquals("další NT 14:00–14:35", plain(countdown(MEDIUM_COMPACT, busy(), at(20, 12, 0)).corner));
        assertEquals("zítra NT 00:00–06:00", plain(countdown(MEDIUM_COMPACT, busy(), at(20, 23, 0)).corner));
        // VT: odpočet už míří na další NT, roh by ho opakoval
        assertNull(countdown(MEDIUM_COMPACT, busy(), at(20, 10, 5)).corner);
        // data končí: přednost má varování
        assertNull(countdown(MEDIUM_COMPACT, busy(), at(21, 3, 0)).corner);
        // 2×2: není místo
        assertNull(countdown(SMALL_COMPACT, busy(), at(20, 12, 0)).corner);
    }

    @Test public void countdownSmallIsCompact() {
        WidgetModel m = countdown(SMALL_COMPACT, busy(), at(20, 12, 0));
        assertEquals(22f, m.headlineSp, 0f);
        assertEquals("„ještě 11 h 45 min“ se vejde na řádek", 13f, m.headlinePrefixSp, 0f);
        assertEquals(12f, m.subSp, 0f);
        assertFalse("osa hodin se do 2×2 nevejde", m.axis);
        assertTrue(m.dayBar);
    }

    @Test public void countdownDataEndingWarnsOnce() {
        // po posledním úseku dat: žádné „dál chybí data“ pod odpočtem, jen jedno varování
        WidgetModel m = countdown(MEDIUM_COMPACT, busy(), at(21, 16, 0));
        assertEquals("8 h", m.headline);
        assertNull(m.sub);
        assertFalse(m.axis);
        assertEquals("⚠ Data jen do 21. 12. – klepněte a obnovte", plain(m.warning));
        // dokud se ještě přepne, řekne kdy
        assertEquals("do 15:00", countdown(MEDIUM_COMPACT, busy(), at(21, 14, 0)).sub);
    }

    @Test public void countdownWithoutToday() {
        WidgetModel m = countdown(MEDIUM_COMPACT, busy(), at(23, 10, 0));
        assertEquals(WidgetModel.Tone.WARNING, m.tone);
        assertEquals("Časy vypršely", m.title);
        assertNull(m.headlinePrefix);
        assertEquals("Obnovte časy", m.headline);
        assertNull(m.sub);
        assertEquals("Platily do 21. 12.", plain(m.list));
        assertFalse(m.dayBar);
        assertFalse(m.axis);
        assertEquals("Stáhněte časy", countdown(MEDIUM_COMPACT, null, at(23, 10, 0)).headline);
    }

    // ------------------------------------------------------------------ všechny vzhledy

    @Test public void everyLookUsesTheSameNoDataWords() {
        HdoSchedule gap = gap();
        for (WidgetStyle look : WidgetStyle.values()) {
            WidgetModel expired = model(look, MEDIUM_COMPACT, busy(), at(23, 10, 0));
            assertEquals(look.name(), "Časy vypršely", expired.title);
            assertEquals(look.name(), "Platily do 21. 12.", plain(expired.list));

            WidgetModel none = model(look, MEDIUM_COMPACT, null, at(23, 10, 0));
            assertEquals(look.name(), "Bez časů NT", none.title);
            assertEquals(look.name(), "Stačí EAN z vyúčtování", none.list);

            WidgetModel missing = model(look, MEDIUM_COMPACT, gap, at(19, 10, 0));
            assertTrue(look.name(), missing.title.endsWith("hybí časy"));
            assertEquals(look.name(), "Další jsou až od 21. 12.", plain(missing.list));
        }
    }

    @Test public void datesInWidgetTextDoNotBreak() {
        assertEquals("Platily do 21.\u00A012.", classic(MEDIUM_COMPACT, busy(), at(23, 10, 0)).list);
    }

    // ------------------------------------------------------------------ tvary

    /** Časy dne, ve kterých se mění, co widget říká: NT, VT, poslední úsek, docházející data, vypršelé. */
    private static final LocalDateTime[] MOMENTS = {
            at(20, 0, 30), at(20, 10, 5), at(20, 12, 0), at(20, 23, 0), at(21, 7, 0), at(21, 16, 0), at(23, 10, 0)};

    private static List<WidgetModel> everyState(WidgetStyle look, WidgetModel.Form f) {
        List<WidgetModel> all = new ArrayList<>();
        for (LocalDateTime now : MOMENTS) all.add(model(look, f, busy(), now));
        all.add(model(look, f, null, at(20, 10, 0)));
        all.add(model(look, f, gap(), at(19, 10, 0)));
        return all;
    }

    @Test public void compactFormsKeepTheSizesOfVersion140() {
        // Pixel launcher (nízké buňky) vypadá jako dosud
        WidgetModel classic = classic(MEDIUM_COMPACT, busy(), at(20, 10, 5));
        assertEquals(20f, classic.titleSp, 0f);
        assertEquals(19f, classic.headlineSp, 0f);
        assertEquals(12f, classic.listSp, 0f);
        assertEquals(20, classic.barDp);
        assertEquals(16f, classic(MEDIUM_COMPACT, null, at(20, 10, 0)).headlineSp, 0f);

        WidgetModel dial = dial(MEDIUM_COMPACT, busy(), at(20, 10, 5)), dialSmall = dial(SMALL_COMPACT, busy(), at(20, 10, 5));
        assertEquals(104, dial.ringDp);
        assertEquals(20f, dial.ringTimeSp, 0f);
        assertEquals(11f, dial.titleSp, 0f);
        assertEquals(96, dialSmall.ringDp);
        assertEquals(18f, dialSmall.ringTimeSp, 0f);

        WidgetModel countdown = countdown(MEDIUM_COMPACT, busy(), at(20, 12, 0));
        assertEquals(14, countdown.barDp);
        assertEquals(10f, countdown.axisSp, 0f);
        assertEquals(12f, countdown.cornerSp, 0f);
        assertEquals(12f, countdown.listSp, 0f);
        assertEquals(22f, countdown(SMALL_COMPACT, busy(), at(20, 12, 0)).headlineSp, 0f);
    }

    @Test public void tallFormsShowTimesAndDatesAtLeast14Sp() {
        for (WidgetStyle look : WidgetStyle.values()) {
            for (WidgetModel.Form f : new WidgetModel.Form[] {SMALL_TALL, MEDIUM_TALL, WIDE_TALL}) {
                for (WidgetModel m : everyState(look, f)) {
                    String where = look + " " + f;
                    if (m.list != null || m.warning != null) assertTrue(where + " úseky", m.listSp >= 14);
                    if (m.sub != null) assertTrue(where + " do …", m.subSp >= 14);
                    if (m.corner != null) assertTrue(where + " roh", m.cornerSp >= 14);
                    if (m.axis) assertTrue(where + " osa", m.axisSp >= 12);
                    assertTrue(where + " hlavní řádek", m.headlineSp >= 14);
                }
            }
        }
    }

    @Test public void largerWidgetNeverShrinksText() {
        // vyšší (nízký → vysoký) ani širší (3×2 → 4×2) widget nic nezmenší
        WidgetModel.Form[][] growth = {
                {SMALL_COMPACT, SMALL_TALL}, {MEDIUM_COMPACT, MEDIUM_TALL}, {WIDE_COMPACT, WIDE_TALL},
                {MEDIUM_COMPACT, WIDE_COMPACT}, {MEDIUM_TALL, WIDE_TALL}};
        for (WidgetStyle look : WidgetStyle.values()) {
            for (WidgetModel.Form[] g : growth) {
                List<WidgetModel> from = everyState(look, g[0]), to = everyState(look, g[1]);
                for (int i = 0; i < from.size(); i++) {
                    WidgetModel a = from.get(i), b = to.get(i);
                    String where = look + " " + g[0] + " → " + g[1] + " #" + i;
                    assertTrue(where, b.titleSp >= a.titleSp);
                    assertTrue(where, b.headlineSp >= a.headlineSp);
                    assertTrue(where, b.headlinePrefixSp >= a.headlinePrefixSp);
                    assertTrue(where, b.listSp >= a.listSp);
                    assertTrue(where, b.subSp >= a.subSp);
                    assertTrue(where, b.cornerSp >= a.cornerSp);
                    assertTrue(where, b.axisSp >= a.axisSp);
                    assertTrue(where, b.ringTimeSp >= a.ringTimeSp);
                    assertTrue(where, b.ringLabelSp >= a.ringLabelSp);
                    assertTrue(where, b.ringDp >= a.ringDp);
                    assertTrue(where, b.barDp >= a.barDp);
                }
            }
        }
    }

    @Test public void barHeightIsTheSameInEveryFormOfOneHeight() {
        // HdoWidget kreslí pruh jen ve dvou výškách a rozložení mají výšku pevně: tabulka se nesmí rozejít
        for (WidgetStyle look : new WidgetStyle[] {WidgetStyle.CLASSIC, WidgetStyle.COUNTDOWN}) {
            for (WidgetModel.Height h : WidgetModel.Height.values()) {
                int medium = WidgetModel.Sizes.of(look, WidgetModel.Form.of(WidgetModel.Width.MEDIUM, h)).barDp;
                for (WidgetModel.Width w : WidgetModel.Width.values()) {
                    assertEquals(look + " " + w + " " + h, medium, WidgetModel.Sizes.of(look, WidgetModel.Form.of(w, h)).barDp);
                }
            }
        }
        assertEquals(26, WidgetModel.Sizes.of(WidgetStyle.CLASSIC, WIDE_TALL).barDp); // widget_tall.xml
        assertEquals(20, WidgetModel.Sizes.of(WidgetStyle.COUNTDOWN, WIDE_TALL).barDp); // widget_countdown_tall.xml
    }

    @Test public void tallFormsSayTheSameAsCompact() {
        // vysoký tvar je větší, ne jiný; výjimky jsou v testech níž
        for (WidgetStyle look : WidgetStyle.values()) {
            for (WidgetModel.Width w : WidgetModel.Width.values()) {
                List<WidgetModel> compact = everyState(look, WidgetModel.Form.of(w, WidgetModel.Height.COMPACT));
                List<WidgetModel> tall = everyState(look, WidgetModel.Form.of(w, WidgetModel.Height.TALL));
                for (int i = 0; i < compact.size(); i++) {
                    WidgetModel a = compact.get(i), b = tall.get(i);
                    String where = look + " " + w + " #" + i;
                    assertEquals(where, a.tone, b.tone);
                    assertEquals(where, a.title, b.title);
                    assertEquals(where, a.headlinePrefix, b.headlinePrefix);
                    assertEquals(where, a.headline, b.headline);
                    assertEquals(where, a.ringLabel, b.ringLabel);
                    assertEquals(where, a.ringTime, b.ringTime);
                    assertEquals(where, a.sub, b.sub);
                    assertEquals(where, a.corner, b.corner);
                    assertEquals(where, a.warning, b.warning);
                    assertEquals(where, a.dayBar, b.dayBar);
                    assertEquals(where, a.axis, b.axis);
                    // jen úseky NT (s pruhem dne), texty bez dat jsou stejné
                    boolean fewerClassicPeriods = look == WidgetStyle.CLASSIC && w == WidgetModel.Width.MEDIUM && a.dayBar;
                    if (!fewerClassicPeriods) assertEquals(where, a.list, b.list);
                    boolean dialEnding = look == WidgetStyle.DIAL && a.warning != null;
                    if (!dialEnding) assertEquals(where, a.listHeading, b.listHeading);
                }
            }
        }
    }

    @Test public void classicListsAsManyPeriodsAsFitInTwoLines() {
        // 3×2 vysoký: větší písmo, tak jen jeden úsek po nejbližším (tři by se při 210 dp nevešly do 2 řádků)
        assertEquals("Pak NT: 14:00–14:35, +5 další", plain(classic(MEDIUM_TALL, busy(), at(20, 10, 5)).list));
        // 4×2: víc místa, víc úseků
        assertEquals("Pak NT: 14:00–14:35, 15:30–16:15, 17:00–18:00, +3 další",
                plain(classic(WIDE_COMPACT, busy(), at(20, 10, 5)).list));
        assertEquals("Pak NT: 14:00–14:35, 15:30–16:15, 17:00–18:00, +3 další",
                plain(classic(WIDE_TALL, busy(), at(20, 10, 5)).list));
        assertEquals("Další NT: 03:15–04:30, 06:30–07:15, 09:00–09:45, 11:30–12:30, +6 další",
                plain(classic(WIDE_TALL, busy(), at(20, 0, 30)).list));
    }

    @Test public void tallDialLeavesOutTheHeadingWhenDataEnd() {
        // úseky jsou pak vždy dnešní; bez „další“ se varování vejde i na dva řádky
        WidgetModel tall = dial(MEDIUM_TALL, busy(), at(21, 7, 0));
        assertNull(tall.listHeading);
        assertEquals("13:00–15:00", plain(tall.list));
        assertEquals("⚠ Data jen do 21. 12.", plain(tall.warning));
        assertEquals("další", dial(MEDIUM_COMPACT, busy(), at(21, 7, 0)).listHeading);
        assertEquals("další", dial(MEDIUM_TALL, busy(), at(20, 10, 5)).listHeading);
    }

    @Test public void dialTimeLeftDoesNotBreakInTheMiddle() {
        // zalomit se smí jen za „ještě“: „ještě 1 h / 25 min“ by se četlo špatně
        assertEquals("ještě 1\u00A0h\u00A025\u00A0min", dial(WIDE_TALL, busy(), at(20, 10, 5)).headline);
    }
}
