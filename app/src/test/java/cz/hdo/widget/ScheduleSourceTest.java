package cz.hdo.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class ScheduleSourceTest {
    private static final String EAN = "859182400123456789";
    private static final LocalDate DEC17 = LocalDate.of(2026, 12, 17);

    private static SignalRow row(String signal, String casy) {
        return new SignalRow(signal, DEC17, casy);
    }

    @Test public void firstSavePicksTheFirstSignal() {
        ScheduleSource source = new ScheduleSource(new MemoryStorage());
        source.saveDownload(EAN, Arrays.asList(row("TOPENI", "10:00-12:00"), row("BOJLER", "00:00-06:00")), DEC17);
        assertEquals("BOJLER", source.selectedSignal());
        assertEquals(Arrays.asList("BOJLER", "TOPENI"), source.signals());
    }

    @Test public void switchingTheSignalShowsItsSchedule() {
        ScheduleSource source = new ScheduleSource(new MemoryStorage());
        source.saveDownload(EAN, Arrays.asList(row("BOJLER", "00:00-06:00"), row("TOPENI", "10:00-12:00")), DEC17);
        source.selectSignal("TOPENI");
        assertEquals("TOPENI", source.selectedSignal());
        assertTrue(source.schedule().isLow(DEC17.atTime(11, 0)));
        assertFalse(source.schedule().isLow(DEC17.atTime(3, 0)));
    }

    @Test public void reDownloadKeepsAChosenSignalThatIsStillPresent() {
        ScheduleSource source = new ScheduleSource(new MemoryStorage());
        source.saveDownload(EAN, Arrays.asList(row("BOJLER", "00:00-06:00"), row("TOPENI", "10:00-12:00")), DEC17);
        source.selectSignal("TOPENI");
        source.saveDownload(EAN, Arrays.asList(row("BOJLER", "01:00-05:00"), row("TOPENI", "13:00-15:00")), DEC17);
        assertEquals("TOPENI", source.selectedSignal());
        assertTrue(source.schedule().isLow(DEC17.atTime(14, 0)));
    }

    @Test public void reDownloadFallsBackToTheFirstSignalWhenTheChosenOneDisappeared() {
        ScheduleSource source = new ScheduleSource(new MemoryStorage());
        source.saveDownload(EAN, Arrays.asList(row("BOJLER", "00:00-06:00"), row("TOPENI", "10:00-12:00")), DEC17);
        source.selectSignal("TOPENI");
        source.saveDownload(EAN, Arrays.asList(row("VYTAPENI", "13:00-15:00"), row("BOJLER2", "01:00-05:00")), DEC17);
        assertEquals("BOJLER2", source.selectedSignal());
        assertTrue(source.schedule().isLow(DEC17.atTime(2, 0)));
        assertFalse(source.schedule().isLow(DEC17.atTime(14, 0)));
    }

    /** Soubor „hdo“, jak ho zapsalo vydání 1.5.0 (a beze změny každé vydání před ním). */
    private static MemoryStorage storedByCurrentRelease() {
        MemoryStorage stored = new MemoryStorage();
        stored.values.put("ean", EAN);
        stored.values.put("signals_json", "["
                + "{\"signal\":\"BOJLER\",\"datum\":\"2026-12-17\",\"casy\":\"00:00-06:00\"},"
                + "{\"signal\":\"TOPENI\",\"datum\":\"2026-12-17\",\"casy\":\"10:00-12:00; 20:00-22:00\"},"
                + "{\"signal\":\"TOPENI\",\"datum\":\"2026-12-18\",\"casy\":\"11:00-13:00\"}]");
        stored.values.put("signal", "TOPENI");
        return stored;
    }

    @Test public void loadsDataStoredByTheCurrentRelease() {
        ScheduleSource source = new ScheduleSource(storedByCurrentRelease());
        assertEquals(EAN, source.ean());
        assertEquals("TOPENI", source.selectedSignal());
        assertEquals(Arrays.asList("BOJLER", "TOPENI"), source.signals());
        HdoSchedule s = source.schedule();
        assertTrue(s.isLow(DEC17.atTime(21, 0)));
        assertFalse(s.isLow(DEC17.atTime(3, 0)));
        assertTrue(s.isLow(DEC17.plusDays(1).atTime(12, 0)));
        assertEquals(DEC17.plusDays(1), s.lastDate());
    }

    /** Dřívější vydání ukládala datum i tak, jak přišlo od ČEZ ("17.12.2026"). */
    @Test public void loadsLegacyCzechDates() {
        MemoryStorage stored = new MemoryStorage();
        stored.values.put("ean", EAN);
        stored.values.put("signals_json", "["
                + "{\"signal\":\"BOJLER\",\"datum\":\"17.12.2026\",\"casy\":\"00:00-06:00\"},"
                + "{\"signal\":\"BOJLER\",\"datum\":\"18.12.26\",\"casy\":\"01:00-05:00\"}]");
        stored.values.put("signal", "BOJLER");
        HdoSchedule s = new ScheduleSource(stored).schedule();
        assertTrue(s.isLow(DEC17.atTime(5, 0)));
        assertTrue(s.isLow(DEC17.plusDays(1).atTime(4, 0)));
        assertFalse(s.isLow(DEC17.plusDays(1).atTime(5, 30)));
    }

    @Test public void nothingStoredMeansNoSchedule() {
        ScheduleSource source = new ScheduleSource(new MemoryStorage());
        assertNull(source.schedule());
        assertEquals("", source.selectedSignal());
        assertEquals("", source.ean());
        assertTrue(source.signals().isEmpty());
    }

    @Test public void unreadableStoredRowsMeanNoSchedule() {
        MemoryStorage stored = new MemoryStorage();
        stored.values.put("signals_json", "not json");
        stored.values.put("signal", "BOJLER");
        assertNull(new ScheduleSource(stored).schedule());
    }

    /** Po aktualizaci aplikace načte nové vydání stejná data a nové stažení drží zvolený signál z nich. */
    @Test public void reDownloadAfterUpdateKeepsTheSignalChosenInTheOldRelease() {
        ScheduleSource source = new ScheduleSource(storedByCurrentRelease());
        source.saveDownload(EAN, Arrays.asList(row("BOJLER", "00:00-06:00"), row("TOPENI", "13:00-15:00")), DEC17);
        assertEquals("TOPENI", source.selectedSignal());
    }

    /** Co uloží tento modul, přečte i nová instance (příští spuštění procesu). */
    @Test public void savedDataLoadsInTheNextProcess() {
        MemoryStorage storage = new MemoryStorage();
        ScheduleSource first = new ScheduleSource(storage);
        first.saveDownload(EAN, Arrays.asList(row("BOJLER", "00:00-06:00"), row("TOPENI", "10:00-12:00")), DEC17);
        first.selectSignal("TOPENI");

        ScheduleSource next = new ScheduleSource(storage);
        assertEquals(EAN, next.ean());
        assertEquals("TOPENI", next.selectedSignal());
        assertTrue(next.schedule().isLow(DEC17.atTime(11, 0)));
    }

    /** Widget a 30sekundové obnovení aplikace čtou rozvrh pořád dokola: bez nového uložení se nesmí parsovat znovu. */
    @Test public void scheduleIsParsedOnceAndReusedUntilTheNextSave() {
        ScheduleSource source = new ScheduleSource(storedByCurrentRelease());
        HdoSchedule loaded = source.schedule();
        assertSame(loaded, source.schedule());

        source.saveDownload(EAN, Arrays.asList(row("TOPENI", "13:00-15:00")), DEC17);
        HdoSchedule saved = source.schedule();
        assertNotSame(loaded, saved);
        assertSame(saved, source.schedule());

        source.selectSignal("TOPENI");
        assertSame(source.schedule(), source.schedule());
    }

    // ------------------------------------------------------------------ změny časů od ČEZ

    private static SignalRow on(String signal, int day, String casy) {
        return new SignalRow(signal, LocalDate.of(2026, 12, day), casy);
    }

    private static List<LocalDate> days(int... days) {
        List<LocalDate> out = new java.util.ArrayList<>();
        for (int d : days) out.add(LocalDate.of(2026, 12, d));
        return out;
    }

    @Test public void firstDownloadHasNoChangesAndRemembersTheDay() {
        ScheduleSource source = new ScheduleSource(new MemoryStorage());
        assertNull(source.downloadedOn());
        source.saveDownload(EAN, Arrays.asList(on("BOJLER", 17, "00:00-06:00")), DEC17);
        assertEquals(DEC17, source.downloadedOn());
        assertTrue(source.changedDays().isEmpty());
    }

    /** ČEZ posunul NT na 19. 12.; 18. 12. zůstal, 21. 12. je nový den dopředu, ne změna. */
    @Test public void reDownloadMarksOnlyDaysWhoseTimesChanged() {
        ScheduleSource source = new ScheduleSource(new MemoryStorage());
        source.saveDownload(EAN, Arrays.asList(on("BOJLER", 18, "00:00-06:00"), on("BOJLER", 19, "00:00-06:00")), DEC17);
        source.saveDownload(EAN, Arrays.asList(on("BOJLER", 18, "00:00-06:00"), on("BOJLER", 19, "01:00-07:00"),
                on("BOJLER", 21, "02:00-08:00")), LocalDate.of(2026, 12, 18));
        assertEquals(days(19), new java.util.ArrayList<>(source.changedDays()));
        assertEquals(LocalDate.of(2026, 12, 18), source.downloadedOn());
    }

    /** Stejné časy jinak zapsané ("0:00-6:00", rozdělené na dva řádky) změna nejsou. */
    @Test public void sameTimesWrittenDifferentlyAreNoChange() {
        ScheduleSource source = new ScheduleSource(new MemoryStorage());
        source.saveDownload(EAN, Arrays.asList(on("BOJLER", 18, "00:00-06:00; 13:00-15:00")), DEC17);
        source.saveDownload(EAN, Arrays.asList(on("BOJLER", 18, "0:00-6:00"), on("BOJLER", 18, "13:00-15:00")), DEC17);
        assertTrue(source.changedDays().isEmpty());
    }

    /** Minulé dny se neporovnávají: na nich už nezáleží. */
    @Test public void daysBeforeTheDownloadAreNotCompared() {
        ScheduleSource source = new ScheduleSource(new MemoryStorage());
        source.saveDownload(EAN, Arrays.asList(on("BOJLER", 17, "00:00-06:00"), on("BOJLER", 18, "00:00-06:00")), DEC17);
        source.saveDownload(EAN, Arrays.asList(on("BOJLER", 17, "01:00-07:00"), on("BOJLER", 18, "01:00-07:00")),
                LocalDate.of(2026, 12, 18));
        assertEquals(days(18), new java.util.ArrayList<>(source.changedDays()));
    }

    /** Druhé stažení téhož dne už nic nového nenajde, ale změnu z prvního nezapomene. */
    @Test public void aSecondDownloadKeepsTheChangeFoundByTheFirst() {
        ScheduleSource source = new ScheduleSource(new MemoryStorage());
        source.saveDownload(EAN, Arrays.asList(on("BOJLER", 19, "00:00-06:00")), DEC17);
        source.saveDownload(EAN, Arrays.asList(on("BOJLER", 19, "01:00-07:00")), DEC17);
        source.saveDownload(EAN, Arrays.asList(on("BOJLER", 19, "01:00-07:00")), DEC17);
        assertEquals(days(19), new java.util.ArrayList<>(source.changedDays()));
        // o den později už 19. 12. pořád platí; po něm se zapomene
        source.saveDownload(EAN, Arrays.asList(on("BOJLER", 20, "01:00-07:00")), LocalDate.of(2026, 12, 20));
        assertTrue(source.changedDays().isEmpty());
    }

    @Test public void changesBelongToTheirSignal() {
        ScheduleSource source = new ScheduleSource(new MemoryStorage());
        source.saveDownload(EAN, Arrays.asList(on("BOJLER", 18, "00:00-06:00"), on("TOPENI", 18, "10:00-12:00")), DEC17);
        source.saveDownload(EAN, Arrays.asList(on("BOJLER", 18, "00:00-06:00"), on("TOPENI", 18, "11:00-13:00")), DEC17);
        assertEquals("BOJLER", source.selectedSignal());
        assertTrue(source.changedDays().isEmpty());
        source.selectSignal("TOPENI");
        assertEquals(days(18), new java.util.ArrayList<>(source.changedDays()));
    }

    /** Jiný EAN je jiné odběrné místo: jeho časy nejsou „změna“. */
    @Test public void anotherEanIsNotAChange() {
        ScheduleSource source = new ScheduleSource(new MemoryStorage());
        source.saveDownload(EAN, Arrays.asList(on("BOJLER", 18, "00:00-06:00")), DEC17);
        source.saveDownload("859182400999999999", Arrays.asList(on("BOJLER", 18, "01:00-07:00")), DEC17);
        assertTrue(source.changedDays().isEmpty());
    }

    @Test public void changesAndTheDownloadDayLoadInTheNextProcess() {
        MemoryStorage storage = new MemoryStorage();
        ScheduleSource first = new ScheduleSource(storage);
        first.saveDownload(EAN, Arrays.asList(on("BOJLER", 19, "00:00-06:00")), DEC17);
        first.saveDownload(EAN, Arrays.asList(on("BOJLER", 19, "01:00-07:00")), DEC17);

        ScheduleSource next = new ScheduleSource(storage);
        assertEquals(DEC17, next.downloadedOn());
        assertEquals(days(19), new java.util.ArrayList<>(next.changedDays()));
    }

    /** Data z vydání, které den stažení a změny neukládalo: bez data, bez změn. */
    @Test public void dataFromAnOlderReleaseHasNoDownloadDayOrChanges() {
        ScheduleSource source = new ScheduleSource(storedByCurrentRelease());
        assertNull(source.downloadedOn());
        assertEquals(Collections.emptySet(), source.changedDays());
    }

    @Test public void unreadableChangesMeanNoChanges() {
        MemoryStorage stored = storedByCurrentRelease();
        stored.values.put("changed_days", "not json");
        stored.values.put("downloaded_on", "yesterday");
        ScheduleSource source = new ScheduleSource(stored);
        assertNull(source.downloadedOn());
        assertTrue(source.changedDays().isEmpty());
    }

    // ------------------------------------------------------------------ oznámení změny (překreslení widgetu)

    @Test public void aSavedDownloadAndANewSignalAnnounceOneChangeEach() {
        int[] changes = {0};
        ScheduleSource source = new ScheduleSource(new MemoryStorage(), () -> changes[0]++);
        source.saveDownload(EAN, Arrays.asList(row("BOJLER", "00:00-06:00"), row("TOPENI", "10:00-12:00")), DEC17);
        assertEquals(1, changes[0]);
        source.selectSignal("TOPENI");
        assertEquals(2, changes[0]);
    }

    /** Výběr signálu na obrazovce ohlásí i ten, který už zvolený je: nic se nezměnilo, widget nechat být. */
    @Test public void choosingTheSameSignalAndReadingAnnounceNothing() {
        int[] changes = {0};
        ScheduleSource source = new ScheduleSource(storedByCurrentRelease(), () -> changes[0]++);
        source.schedule();
        source.ean();
        source.signals();
        source.changedDays();
        source.downloadedOn();
        source.selectSignal(source.selectedSignal());
        assertEquals(0, changes[0]);
    }

    /** Kdo se o změně dozví, čte už nová a uložená data. */
    @Test public void theChangeIsAnnouncedAfterItIsSaved() {
        MemoryStorage storage = new MemoryStorage();
        List<String> seen = new java.util.ArrayList<>();
        ScheduleSource[] source = new ScheduleSource[1];
        source[0] = new ScheduleSource(storage,
                () -> seen.add(source[0].selectedSignal() + " " + new ScheduleSource(storage).selectedSignal()));
        source[0].saveDownload(EAN, Arrays.asList(row("BOJLER", "00:00-06:00"), row("TOPENI", "10:00-12:00")), DEC17);
        source[0].selectSignal("TOPENI");
        assertEquals(Arrays.asList("BOJLER BOJLER", "TOPENI TOPENI"), seen);
    }

    /** Widget čte rozvrh i z jiného vlákna: oznámení nesmí držet zámek. */
    @Test(timeout = 10_000) public void theChangeIsAnnouncedOutsideTheLock() {
        ScheduleSource[] source = new ScheduleSource[1];
        boolean[] read = {false};
        source[0] = new ScheduleSource(new MemoryStorage(), () -> {
            Thread widget = new Thread(() -> read[0] = source[0].schedule() != null);
            widget.start();
            try {
                widget.join();
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        });
        source[0].saveDownload(EAN, Arrays.asList(row("BOJLER", "00:00-06:00")), DEC17);
        assertTrue(read[0]);
    }

    @Test public void aFailedSaveKeepsThePreviousTimesAndAnnouncesNothing() {
        MemoryStorage storage = new MemoryStorage();
        int[] changes = {0};
        ScheduleSource source = new ScheduleSource(storage, () -> changes[0]++);
        source.saveDownload(EAN, Arrays.asList(row("BOJLER", "00:00-06:00")), DEC17);
        storage.full = true;
        assertThrows(UncheckedIOException.class,
                () -> source.saveDownload(EAN, Arrays.asList(row("TOPENI", "10:00-12:00")), DEC17.plusDays(1)));
        assertEquals(1, changes[0]);
        assertEquals("BOJLER", source.selectedSignal());
        assertTrue(source.schedule().isLow(DEC17.atTime(3, 0)));
        assertEquals(DEC17, source.downloadedOn());
    }

    /** Volba signálu při plném telefonu platí aspoň do konce procesu, jako dřív; aplikace nespadne. */
    @Test public void aSignalThatCannotBeSavedIsStillShown() {
        MemoryStorage storage = storedByCurrentRelease();
        int[] changes = {0};
        ScheduleSource source = new ScheduleSource(storage, () -> changes[0]++);
        storage.full = true;
        source.selectSignal("BOJLER");
        assertEquals("BOJLER", source.selectedSignal());
        assertEquals(1, changes[0]);
    }
}
