package cz.hdo.widget;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.AfterClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;

public class HdoFormatTest {

    /** Délky z testů jdou do app/src/test/fixtures/hdo-format.json; demo (hoursText) musí dát totéž. */
    private static final GoldenFixture FIXTURE = new GoldenFixture("hdo-format.json", HdoFormatTest.class);
    @Rule public final TestRule countsTests = FIXTURE.counter();
    private static final List<Object> HOURS = new ArrayList<>();

    private static String recordedHours(int minutes) {
        String text = HdoFormat.hours(minutes);
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("minutes", minutes);
        entry.put("text", text);
        HOURS.add(entry);
        return text;
    }

    @AfterClass public static void writeFixture() throws IOException {
        FIXTURE.writeIfAllRan(Map.of("hours", HOURS));
    }

    /** Součet hodin NT v kartě dne (v demu hoursText). */
    @Test public void hours() {
        assertEquals("10 h", recordedHours(600));
        assertEquals("10,5 h", recordedHours(630));
        assertEquals("10,25 h", recordedHours(615));
        assertEquals("0 h", recordedHours(0));
        assertEquals("24 h", recordedHours(1440));
    }

    /** Na dvě desetinná místa, polovina nahoru: 1 min je 0,0166… h. */
    @Test public void hoursRoundToHundredths() {
        assertEquals("0,02 h", recordedHours(1));
        assertEquals("0,08 h", recordedHours(5));
        assertEquals("0,42 h", recordedHours(25));
        assertEquals("0,58 h", recordedHours(35));
        assertEquals("7,33 h", recordedHours(440));
        assertEquals("7,67 h", recordedHours(460));
    }

    @Test public void dataOnlyUntil() {
        assertEquals("⚠ Data jen do 18. 12. – klepněte a obnovte",
                HdoFormat.dataOnlyUntil(LocalDate.of(2026, 12, 18), "klepněte a obnovte"));
    }
}
