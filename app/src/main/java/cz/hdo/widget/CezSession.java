package cz.hdo.widget;

import java.io.IOException;
import java.util.List;

/**
 * Jedna relace s ČEZ: jeden obrázek s kódem a jeden pokus o stažení, protože kód platí jen jednou.
 * V aplikaci {@link CezApi} přes HTTP, v testech scénář. Volá se mimo hlavní vlákno.
 */
interface CezSession {

    /** Chyba, kterou hlásí ČEZ (text je určený uživateli). */
    final class CezException extends Exception {
        CezException(String message) {
            super(message);
        }
    }

    /** Obrázek s kódem, jak přišel (PNG); dekóduje ho obrazovka. */
    byte[] fetchCaptcha() throws IOException;

    /** Časy NT pro EAN na zhruba týden dopředu, pro všechny signály odběrného místa. */
    List<SignalRow> fetchRows(String ean, String captcha) throws IOException, CezException;
}
