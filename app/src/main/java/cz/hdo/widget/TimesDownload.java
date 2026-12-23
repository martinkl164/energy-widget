package cz.hdo.widget;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

/**
 * Celé stažení časů od ČEZ: kontrola vstupu, jedno použití kódu, dotaz, uložení, výsledek a nový kód.
 * Obrazovka jen ukazuje {@link State} a předává klepnutí. Překreslení widgetu ohlásí {@link ScheduleSource}.
 * Bez Androidu, aby šlo celé stažení testovat; port je v demo/index.html.
 *
 * <p>Všechny metody i {@link Screen} se volají na hlavním vlákně, dotazy běží na vlákně network.
 * Zavření obrazovky nic nezruší: rozběhnuté stažení se dokončí a uloží, jen už nemá komu co hlásit.
 */
final class TimesDownload {

    static final String MSG_BAD_EAN = "EAN má 18 číslic a začíná 8591824… Najdete ho na faktuře nebo ve smlouvě.";
    static final String MSG_NO_CODE = "Opište kód z obrázku.";

    /** Druh zprávy (na obrazovce barva). */
    enum Tone { INFO, OK, ERROR }

    /** Co má obrazovka ukázat. */
    static final class State {
        /** Obrázek s kódem, který teď platí; null, dokud se nenačte (není co opisovat). */
        final byte[] image;
        /** Stahuje se: tlačítko je vypnuté. */
        final boolean running;
        /** "" když není co říct. */
        final String message;
        final Tone tone;

        State(byte[] image, boolean running, String message, Tone tone) {
            this.image = image;
            this.running = running;
            this.message = message;
            this.tone = tone;
        }
    }

    interface Screen {
        void show(State state);

        /** Nové časy jsou uložené. */
        void downloaded();
    }

    private final Supplier<CezSession> cez;
    private final ScheduleSource source;
    private final TariffClock clock;
    private final Executor network;
    private final Executor ui;
    private final Screen screen;

    /** Poslední relace: jen ona smí změnit, co obrazovka ukazuje. */
    private CezSession session;
    private byte[] image;
    private boolean running;
    private String message = "";
    private Tone tone = Tone.INFO;
    /** message je chyba obrázku: s dalším kódem přestane platit (výsledek stažení zůstane). */
    private boolean imageError;
    /** Píše hlavní vlákno, čte i síťové. */
    private volatile boolean closed;

    /**
     * @param cez     nová relace s ČEZ
     * @param network kde běží dotazy, jeden po druhém
     * @param ui      hlavní vlákno
     */
    TimesDownload(Supplier<CezSession> cez, ScheduleSource source, TariffClock clock, Executor network, Executor ui,
                  Screen screen) {
        this.cez = cez;
        this.source = source;
        this.clock = clock;
        this.network = network;
        this.ui = ui;
        this.screen = screen;
    }

    /** Načte nový kód. Během stahování nic: po něm se nový načte sám. */
    void newCode() {
        if (closed || running) return;
        CezSession current = cez.get();
        session = current;
        image = null;
        if (imageError) setMessage("", Tone.INFO);
        show();
        network.execute(() -> {
            if (closed) return;
            try {
                byte[] loaded = current.fetchCaptcha();
                ui.execute(() -> imageLoaded(current, loaded));
            } catch (Exception e) {
                ui.execute(() -> imageFailed(current, e.getMessage()));
            }
        });
    }

    /** Obrazovka nedokázala obrázek ze {@link State} dekódovat. */
    void imageUnreadable(byte[] unreadable) {
        if (image == unreadable) imageFailed(session, "ČEZ nevrátil obrázek s kódem (HTTP 200).");
    }

    private void imageLoaded(CezSession from, byte[] loaded) {
        if (closed || from != session) return;
        image = loaded;
        show();
    }

    private void imageFailed(CezSession from, String reason) {
        if (closed || from != session || running) return;
        image = null;
        setMessage("Nepodařilo se načíst obrázek s kódem: " + reason
                + "\nZkontrolujte internet a klepněte na „Nový kód“.", Tone.ERROR);
        imageError = true;
        show();
    }

    /** Stáhne časy pro EAN a kód tak, jak je uživatel napsal; během jiného stahování nic. */
    void start(String typedEan, String typedCode) {
        if (closed || running || session == null) return;
        String ean = typedEan.replaceAll("\\s", ""), code = typedCode.trim();
        String inputError = !ean.matches("\\d{18}") ? MSG_BAD_EAN : code.isEmpty() ? MSG_NO_CODE : null;
        if (inputError != null) { // nic se neodeslalo, kód platí dál
            setMessage(inputError, Tone.ERROR);
            show();
            return;
        }
        running = true;
        setMessage("Stahuji časy od ČEZ…", Tone.INFO);
        show();
        CezSession current = session;
        network.execute(() -> {
            String error = download(current, ean, code); // i po zavření obrazovky
            ui.execute(() -> finished(error));
        });
    }

    /** Stáhne a uloží časy; vrátí chybu pro uživatele, nebo null. */
    private String download(CezSession from, String ean, String code) {
        try {
            List<SignalRow> rows = from.fetchRows(ean, code);
            source.saveDownload(ean, rows, clock.today());
            return null;
        } catch (CezSession.CezException e) {
            return e.getMessage();
        } catch (Exception e) {
            return "Stažení selhalo: " + e.getMessage();
        }
    }

    private void finished(String error) {
        if (closed) return;
        running = false;
        if (error != null) setMessage(error, Tone.ERROR);
        else setMessage("Staženo.", Tone.OK);
        if (error == null) screen.downloaded();
        newCode(); // kód platí jen jednou, i po chybě; ukáže i výsledek
    }

    /** Obrazovka se zavřela: nic dalšího nezačne a nic se jí nehlásí. */
    void close() {
        closed = true;
    }

    private void setMessage(String text, Tone newTone) {
        message = text;
        tone = newTone;
        imageError = false;
    }

    private void show() {
        screen.show(new State(image, running, message, tone));
    }
}
