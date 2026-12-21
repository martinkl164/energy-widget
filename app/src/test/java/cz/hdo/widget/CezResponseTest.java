package cz.hdo.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.junit.Test;

public class CezResponseTest {

    private static String fixture(String name) throws Exception {
        try (InputStream in = CezResponseTest.class.getResourceAsStream("/cez/" + name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static void assertError(CezResponse r, CezResponse.ErrorKind kind, String message) {
        assertTrue(!r.isOk());
        assertEquals(kind, r.errorKind);
        assertEquals(message, r.errorMessage);
        assertNull(r.rows);
    }

    @Test public void success() throws Exception {
        CezResponse r = CezResponse.parse(200, fixture("success.json"));
        assertTrue(r.isOk());
        assertNull(r.errorKind);
        assertNull(r.errorMessage);
        List<SignalRow> rows = r.rows;
        assertEquals(3, rows.size());
        assertEquals(java.util.Arrays.asList("EVV1", "EVV2"), SignalRow.signalNames(rows));
        assertEquals(LocalDate.of(2026, 12, 17), rows.get(0).date);
        assertEquals("00:00-06:00; 13:00-15:00", rows.get(0).casy);
        assertEquals(LocalDate.of(2026, 12, 18), rows.get(1).date);
        assertEquals("22:00-24:00", rows.get(2).casy);
    }

    @Test public void nestedDataWrapper() throws Exception {
        CezResponse r = CezResponse.parse(200, fixture("nested-data.json"));
        assertTrue(r.isOk());
        assertEquals(1, r.rows.size());
        assertEquals(LocalDate.of(2026, 2, 1), r.rows.get(0).date);
    }

    @Test public void wrongCaptcha() throws Exception {
        String msg = "Kód z obrázku nesouhlasí. Opište prosím nový.";
        assertError(CezResponse.parse(200, fixture("wrong-captcha.json")),
                CezResponse.ErrorKind.BAD_CAPTCHA, msg);
        // captcha vyhrává i nad chybovým stavem
        assertError(CezResponse.parse(400, fixture("wrong-captcha.json")),
                CezResponse.ErrorKind.BAD_CAPTCHA, msg);
    }

    @Test public void errorStatusWithMessage() throws Exception {
        assertError(CezResponse.parse(400, fixture("error-with-message.json")),
                CezResponse.ErrorKind.CEZ_MESSAGE, "EAN nebyl nalezen.");
        assertError(CezResponse.parse(500, fixture("error-with-message.json")),
                CezResponse.ErrorKind.CEZ_MESSAGE, "EAN nebyl nalezen.");
    }

    @Test public void status400WithoutMessage() throws Exception {
        assertError(CezResponse.parse(400, fixture("error-no-message.json")),
                CezResponse.ErrorKind.BAD_REQUEST,
                "ČEZ dotaz odmítl. Zkontrolujte EAN a opište nový kód.");
    }

    @Test public void otherErrorStatusWithoutMessage() throws Exception {
        assertError(CezResponse.parse(503, fixture("error-no-message.json")),
                CezResponse.ErrorKind.HTTP_ERROR, "ČEZ vrátil chybu HTTP 503.");
    }

    @Test public void emptySignalList() throws Exception {
        assertError(CezResponse.parse(200, fixture("empty-signals.json")),
                CezResponse.ErrorKind.NO_ROWS,
                "Pro tento EAN ČEZ nevrátil žádné časy HDO. Zkontrolujte EAN.");
    }

    @Test public void emptySignalListWithCezMessageUsesIt() {
        String body = "{\"data\":{\"signals\":[]},\"flashMessages\":"
                + "[{\"key\":\"X\",\"type\":\"ERROR\",\"text\":\"Nic tu není.\"}]}";
        assertError(CezResponse.parse(200, body), CezResponse.ErrorKind.NO_ROWS, "Nic tu není.");
    }

    @Test public void missingDataIsNoRows() {
        assertError(CezResponse.parse(200, "{}"), CezResponse.ErrorKind.NO_ROWS,
                "Pro tento EAN ČEZ nevrátil žádné časy HDO. Zkontrolujte EAN.");
    }

    @Test public void malformedDateRowIsSkipped() throws Exception {
        CezResponse r = CezResponse.parse(200, fixture("malformed-date.json"));
        assertTrue(r.isOk());
        assertEquals(1, r.rows.size());
        assertEquals(LocalDate.of(2026, 12, 17), r.rows.get(0).date);
    }

    @Test public void onlyMalformedDatesIsNoRows() throws Exception {
        assertError(CezResponse.parse(200, fixture("only-malformed-date.json")),
                CezResponse.ErrorKind.NO_ROWS,
                "Pro tento EAN ČEZ nevrátil žádné časy HDO. Zkontrolujte EAN.");
    }

    @Test public void nonJsonBody() throws Exception {
        assertError(CezResponse.parse(200, fixture("unexpected.html")),
                CezResponse.ErrorKind.UNEXPECTED_BODY, "ČEZ vrátil nečekanou odpověď (HTTP 200).");
        assertError(CezResponse.parse(502, "<html>"),
                CezResponse.ErrorKind.UNEXPECTED_BODY, "ČEZ vrátil nečekanou odpověď (HTTP 502).");
    }

    @Test public void nullAndEmptyBodyAreUnexpected() {
        assertError(CezResponse.parse(500, null),
                CezResponse.ErrorKind.UNEXPECTED_BODY, "ČEZ vrátil nečekanou odpověď (HTTP 500).");
        assertError(CezResponse.parse(200, ""),
                CezResponse.ErrorKind.UNEXPECTED_BODY, "ČEZ vrátil nečekanou odpověď (HTTP 200).");
    }
}
