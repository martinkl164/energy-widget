package cz.hdo.widget;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import org.junit.Test;

/** Celé stažení časů tak, jak ho řídí obrazovka: ČEZ podle scénáře, úložiště v paměti, práce spouštěná testem. */
public class TimesDownloadTest {

    private static final String EAN = "859182400123456789";
    private static final String BAD_EAN = "EAN má 18 číslic a začíná 8591824… Najdete ho na faktuře nebo ve smlouvě.";
    private static final String NO_CODE = "Opište kód z obrázku.";
    private static final String RUNNING = "Stahuji časy od ČEZ…";
    private static final String NO_IMAGE_HELP = "\nZkontrolujte internet a klepněte na „Nový kód“.";
    private static final LocalDate DEC18 = LocalDate.of(2026, 12, 18);

    /** Relace s ČEZ podle scénáře; obrázek nese číslo relace. */
    private static final class ScriptedSession implements CezSession {
        final byte[] image;
        IOException imageFailure;
        Exception failure;
        List<SignalRow> rows = List.of(new SignalRow("BOJLER", DEC18, "00:00-06:00"));
        final List<String> sent = new ArrayList<>();

        ScriptedSession(int number) {
            image = new byte[] {(byte) number};
        }

        @Override public byte[] fetchCaptcha() throws IOException {
            if (imageFailure != null) throw imageFailure;
            return image;
        }

        @Override public List<SignalRow> fetchRows(String ean, String code) throws IOException, CezException {
            sent.add(ean + " " + code);
            if (failure instanceof IOException) throw (IOException) failure;
            if (failure instanceof CezException) throw (CezException) failure;
            if (failure != null) throw (RuntimeException) failure;
            return rows;
        }
    }

    private final List<ScriptedSession> sessions = new ArrayList<>();
    /** Práce na síti a zprávy pro obrazovku čekají, dokud je test nespustí. */
    private final Queue<Runnable> network = new ArrayDeque<>(), ui = new ArrayDeque<>();
    private final List<TimesDownload.State> shown = new ArrayList<>();
    private final MemoryStorage storage = new MemoryStorage();
    private int widgetRedraws, successes;
    private final ScheduleSource source = new ScheduleSource(storage, () -> widgetRedraws++);
    /** V Praze je už 18. 12., v Londýně ještě 17. 12. */
    private final TariffClock clock =
            new TariffClock(Clock.fixed(Instant.parse("2026-12-17T23:30:00Z"), ZoneId.of("Europe/London")));
    private final TimesDownload download = new TimesDownload(() -> {
        ScriptedSession s = new ScriptedSession(sessions.size() + 1);
        sessions.add(s);
        return s;
    }, source, clock, network::add, ui::add, new TimesDownload.Screen() {
        @Override public void show(TimesDownload.State state) {
            shown.add(state);
        }

        @Override public void downloaded() {
            successes++;
        }
    });

    private void runAll() {
        while (!network.isEmpty() || !ui.isEmpty()) (network.isEmpty() ? ui : network).remove().run();
    }

    private ScriptedSession session(int number) {
        return sessions.get(number - 1);
    }

    private TimesDownload.State now() {
        return shown.get(shown.size() - 1);
    }

    private void assertMessage(String text, TimesDownload.Tone tone) {
        assertEquals(text, now().message);
        assertEquals(tone, now().tone);
    }

    private void assertImageOf(int session) {
        assertEquals("jiná relace", session, sessions.size());
        assertArrayEquals(session(session).image, now().image);
    }

    /** Obrazovka otevřená s načteným obrázkem první relace. */
    private void open() {
        download.newCode();
        runAll();
    }

    @Test public void openingLoadsTheImageAndSaysNothing() {
        download.newCode();
        assertNull(now().image);
        runAll();
        assertImageOf(1);
        assertEquals("", now().message);
        assertFalse(now().running);
    }

    @Test public void successSavesTheTimesRedrawsTheWidgetAndLoadsANewCode() {
        open();
        download.start(EAN, "ab12");
        assertTrue(now().running);
        assertMessage(RUNNING, TimesDownload.Tone.INFO);
        assertEquals(0, successes);
        runAll();
        assertFalse(now().running);
        assertMessage("Staženo.", TimesDownload.Tone.OK);
        assertEquals(1, successes);
        assertEquals(1, widgetRedraws);
        assertEquals(EAN, source.ean());
        assertTrue(source.schedule().isLow(DEC18.atTime(3, 0)));
        assertImageOf(2);
        assertEquals(List.of(EAN + " ab12"), session(1).sent);
    }

    @Test public void theDownloadBelongsToTheCzechDay() {
        open();
        download.start(EAN, "ab12");
        runAll();
        assertEquals(DEC18, source.downloadedOn());
    }

    @Test public void spacesInTheInputAreAccepted() {
        open();
        download.start(" 859182 400123 456789\n", "  ab12 ");
        runAll();
        assertEquals(List.of(EAN + " ab12"), session(1).sent);
        assertEquals(EAN, source.ean());
    }

    /** Nic se neodešle, takže kód platí dál a nový se nenačítá. */
    @Test public void aWrongInputIsRefusedBeforeAnythingIsSent() {
        open();
        String[][] cases = {
                {"85918240012345678", "x", BAD_EAN}, {"85918240012345678a", "x", BAD_EAN}, {"", "x", BAD_EAN},
                {"123", "", BAD_EAN}, // EAN se kontroluje první
                {EAN, "", NO_CODE}, {EAN, "   ", NO_CODE}};
        for (String[] c : cases) {
            download.start(c[0], c[1]);
            assertMessage(c[2], TimesDownload.Tone.ERROR);
            assertFalse(now().running);
            assertTrue(network.isEmpty());
            assertImageOf(1);
        }
        assertEquals(0, widgetRedraws);
        download.start(EAN, "ab12");
        runAll();
        assertMessage("Staženo.", TimesDownload.Tone.OK);
    }

    private void assertFailure(String message) {
        assertFalse(now().running);
        assertMessage(message, TimesDownload.Tone.ERROR);
        assertImageOf(2); // kód platí jen jednou, i po chybě
        assertEquals(0, successes);
        assertEquals(0, widgetRedraws);
        assertNull(source.schedule());
    }

    @Test public void aWrongCodeShowsTheReasonAndANewCode() {
        open();
        session(1).failure = new CezSession.CezException(CezResponse.MSG_BAD_CAPTCHA);
        download.start(EAN, "xxxx");
        runAll();
        assertFailure("Kód z obrázku nesouhlasí. Opište prosím nový.");
    }

    @Test public void noInternetSaysWhatFailed() {
        open();
        session(1).failure = new IOException("Unable to resolve host");
        download.start(EAN, "ab12");
        runAll();
        assertFailure("Stažení selhalo: Unable to resolve host");
    }

    @Test public void anUnexpectedErrorIsAFailedDownloadToo() {
        open();
        session(1).failure = new IllegalArgumentException("nečekané");
        download.start(EAN, "ab12");
        runAll();
        assertFailure("Stažení selhalo: nečekané");
    }

    @Test public void aFailedSaveIsAFailedDownload() {
        open();
        storage.full = true;
        download.start(EAN, "ab12");
        runAll();
        assertFailure("Stažení selhalo: v telefonu není místo");
    }

    @Test public void aFailureKeepsTheOldTimes() {
        open();
        download.start(EAN, "ab12");
        runAll();
        session(2).failure = new IOException("timeout");
        download.start("859182400999999999", "cd34");
        runAll();
        assertEquals(EAN, source.ean());
        assertTrue(source.schedule().isLow(DEC18.atTime(3, 0)));
        assertEquals(1, widgetRedraws);
    }

    @Test public void aSecondStartWhileOneIsRunningIsIgnored() {
        open();
        download.start(EAN, "ab12");
        download.start(EAN, "cd34");
        runAll();
        assertEquals(List.of(EAN + " ab12"), session(1).sent);
        assertEquals(2, sessions.size());
        assertEquals(1, successes);
    }

    /** Po stažení se nový kód načte sám; klepnutí během něj nesmí zahodit výsledek ani kód, který se právě používá. */
    @Test public void aNewCodeAskedForDuringTheDownloadComesAfterIt() {
        open();
        download.start(EAN, "ab12");
        download.newCode();
        assertTrue(now().running);
        assertMessage(RUNNING, TimesDownload.Tone.INFO);
        runAll();
        assertMessage("Staženo.", TimesDownload.Tone.OK);
        assertImageOf(2);
    }

    // ------------------------------------------------------------------ obrázek s kódem

    @Test public void anImageThatCannotBeLoadedSaysWhatToDo() {
        download.newCode();
        session(1).imageFailure = new IOException("timeout");
        runAll();
        assertNull(now().image);
        assertMessage("Nepodařilo se načíst obrázek s kódem: timeout" + NO_IMAGE_HELP, TimesDownload.Tone.ERROR);
    }

    @Test public void anImageThatCannotBeDecodedGivesTheSameMessage() {
        open();
        download.imageUnreadable(now().image);
        assertNull(now().image);
        assertMessage("Nepodařilo se načíst obrázek s kódem: ČEZ nevrátil obrázek s kódem (HTTP 200)." + NO_IMAGE_HELP,
                TimesDownload.Tone.ERROR);
    }

    /** Několik klepnutí na „Nový kód“: platí jen poslední obrázek a jeho chyba. */
    @Test public void onlyTheLatestImageAndItsErrorAreShown() {
        download.newCode();
        download.newCode();
        session(1).imageFailure = new IOException("stará chyba");
        runAll();
        assertImageOf(2);
        assertEquals("", now().message);

        download.newCode();
        download.newCode();
        session(4).imageFailure = new IOException("nová chyba");
        runAll();
        assertNull("obrázek třetí relace přišel, ale už neplatí", now().image);
        assertMessage("Nepodařilo se načíst obrázek s kódem: nová chyba" + NO_IMAGE_HELP, TimesDownload.Tone.ERROR);
    }

    @Test public void anImageErrorDisappearsWithTheNextCode() {
        download.newCode();
        session(1).imageFailure = new IOException("timeout");
        runAll();
        download.newCode();
        assertEquals("", now().message);
        runAll();
        assertImageOf(2);
    }

    /** Výsledek stažení čte uživatel, i když si hned řekne o jiný kód. */
    @Test public void theResultStaysWhenANewCodeIsAskedFor() {
        open();
        session(1).failure = new CezSession.CezException(CezResponse.MSG_BAD_CAPTCHA);
        download.start(EAN, "xxxx");
        runAll();
        download.newCode();
        runAll();
        assertImageOf(3);
        assertMessage(CezResponse.MSG_BAD_CAPTCHA, TimesDownload.Tone.ERROR);
    }

    /** Stažení začalo dřív, než přišel obrázek: jeho chyba nesmí přepsat zprávu o stahování. */
    @Test public void anImageErrorDoesNotReplaceTheRunningDownload() {
        download.newCode();
        session(1).imageFailure = new IOException("timeout");
        download.start(EAN, "ab12");
        network.remove().run();
        ui.remove().run();
        assertTrue(now().running);
        assertMessage(RUNNING, TimesDownload.Tone.INFO);
        runAll();
        assertMessage("Staženo.", TimesDownload.Tone.OK);
    }

    // ------------------------------------------------------------------ zavřená obrazovka

    @Test public void closingTheScreenLetsTheDownloadFinishAndRedrawTheWidget() {
        open();
        download.start(EAN, "ab12");
        int reported = shown.size();
        download.close();
        runAll();
        assertTrue(source.schedule().isLow(DEC18.atTime(3, 0)));
        assertEquals(1, widgetRedraws);
        assertEquals("zavřené obrazovce se nic nehlásí", reported, shown.size());
        assertEquals(0, successes);
        assertEquals("po zavření nic nového nezačne", 1, sessions.size());
    }

    @Test public void closingBetweenTheSaveAndTheReportReportsNothing() {
        open();
        download.start(EAN, "ab12");
        network.remove().run();
        int reported = shown.size();
        download.close();
        runAll();
        assertEquals(1, widgetRedraws);
        assertEquals(reported, shown.size());
        assertEquals(1, sessions.size());
    }

    @Test public void nothingStartsAfterClosing() {
        open();
        download.newCode(); // čeká ve frontě
        session(2).imageFailure = new IOException("nesmí se načítat");
        int reported = shown.size();
        download.close();
        download.newCode();
        download.start(EAN, "ab12");
        runAll();
        assertEquals(2, sessions.size());
        assertTrue(session(2).sent.isEmpty());
        assertEquals(reported, shown.size());
    }
}
