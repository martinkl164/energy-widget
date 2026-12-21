package cz.hdo.widget;

import static org.junit.Assert.assertEquals;

import java.time.LocalDate;
import org.json.JSONArray;
import org.junit.Test;

public class SignalRowTest {

    @Test public void parsesCezDateFormats() {
        LocalDate dec17 = LocalDate.of(2026, 12, 17);
        assertEquals(dec17, SignalRow.parseDate("17.12.2026"));
        assertEquals(LocalDate.of(2026, 2, 1), SignalRow.parseDate("1.2.2026"));
        assertEquals(dec17, SignalRow.parseDate("17. 12. 26"));
        assertEquals(dec17, SignalRow.parseDate("2026-12-17"));
        assertEquals(dec17, SignalRow.parseDate("17.12.2026 00:00:00"));
    }

    /** Uložená data z aktuálního vydání (ISO datum) i ze starší verze ("17.12.2026") se musí načíst. */
    @Test public void storedRowsInBothFormatsStillLoad() throws Exception {
        JSONArray stored = new JSONArray("["
                + "{\"signal\":\"EVV1\",\"datum\":\"2026-12-17\",\"casy\":\"00:00-06:00\"},"
                + "{\"signal\":\"EVV1\",\"datum\":\"18.12.2026\",\"casy\":\"01:00-05:00\"}]");
        java.util.List<SignalRow> rows = SignalRow.listFromJson(stored);
        assertEquals(2, rows.size());
        assertEquals(LocalDate.of(2026, 12, 17), rows.get(0).date);
        assertEquals("00:00-06:00", rows.get(0).casy);
        assertEquals(LocalDate.of(2026, 12, 18), rows.get(1).date);
        assertEquals("EVV1", rows.get(1).signal);
    }
}
