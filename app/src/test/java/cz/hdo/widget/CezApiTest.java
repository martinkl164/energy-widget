package cz.hdo.widget;

import static org.junit.Assert.assertEquals;

import java.time.LocalDate;
import org.junit.Test;

public class CezApiTest {

    @Test public void parsesCezDateFormats() {
        LocalDate dec17 = LocalDate.of(2026, 12, 17);
        assertEquals(dec17, CezApi.parseDate("17.12.2026"));
        assertEquals(LocalDate.of(2026, 2, 1), CezApi.parseDate("1.2.2026"));
        assertEquals(dec17, CezApi.parseDate("17. 12. 26"));
        assertEquals(dec17, CezApi.parseDate("2026-12-17"));
        assertEquals(dec17, CezApi.parseDate("17.12.2026 00:00:00"));
    }
}
