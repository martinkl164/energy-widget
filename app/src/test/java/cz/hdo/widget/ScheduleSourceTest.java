package cz.hdo.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.util.Arrays;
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
        source.saveDownload(EAN, Arrays.asList(row("TOPENI", "10:00-12:00"), row("BOJLER", "00:00-06:00")));
        assertEquals("BOJLER", source.selectedSignal());
        assertEquals(Arrays.asList("BOJLER", "TOPENI"), source.signals());
    }

    @Test public void switchingTheSignalShowsItsSchedule() {
        ScheduleSource source = new ScheduleSource(new MemoryStorage());
        source.saveDownload(EAN, Arrays.asList(row("BOJLER", "00:00-06:00"), row("TOPENI", "10:00-12:00")));
        source.selectSignal("TOPENI");
        assertEquals("TOPENI", source.selectedSignal());
        assertTrue(source.schedule().isLow(DEC17.atTime(11, 0)));
        assertFalse(source.schedule().isLow(DEC17.atTime(3, 0)));
    }

    @Test public void reDownloadKeepsAChosenSignalThatIsStillPresent() {
        ScheduleSource source = new ScheduleSource(new MemoryStorage());
        source.saveDownload(EAN, Arrays.asList(row("BOJLER", "00:00-06:00"), row("TOPENI", "10:00-12:00")));
        source.selectSignal("TOPENI");
        source.saveDownload(EAN, Arrays.asList(row("BOJLER", "01:00-05:00"), row("TOPENI", "13:00-15:00")));
        assertEquals("TOPENI", source.selectedSignal());
        assertTrue(source.schedule().isLow(DEC17.atTime(14, 0)));
    }

    @Test public void reDownloadFallsBackToTheFirstSignalWhenTheChosenOneDisappeared() {
        ScheduleSource source = new ScheduleSource(new MemoryStorage());
        source.saveDownload(EAN, Arrays.asList(row("BOJLER", "00:00-06:00"), row("TOPENI", "10:00-12:00")));
        source.selectSignal("TOPENI");
        source.saveDownload(EAN, Arrays.asList(row("VYTAPENI", "13:00-15:00"), row("BOJLER2", "01:00-05:00")));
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
        source.saveDownload(EAN, Arrays.asList(row("BOJLER", "00:00-06:00"), row("TOPENI", "13:00-15:00")));
        assertEquals("TOPENI", source.selectedSignal());
    }

    /** Co uloží tento modul, přečte i nová instance (příští spuštění procesu). */
    @Test public void savedDataLoadsInTheNextProcess() {
        MemoryStorage storage = new MemoryStorage();
        ScheduleSource first = new ScheduleSource(storage);
        first.saveDownload(EAN, Arrays.asList(row("BOJLER", "00:00-06:00"), row("TOPENI", "10:00-12:00")));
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

        source.saveDownload(EAN, Arrays.asList(row("TOPENI", "13:00-15:00")));
        HdoSchedule saved = source.schedule();
        assertNotSame(loaded, saved);
        assertSame(saved, source.schedule());

        source.selectSignal("TOPENI");
        assertSame(source.schedule(), source.schedule());
    }
}
