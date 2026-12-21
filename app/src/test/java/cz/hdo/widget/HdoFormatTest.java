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

    private static String hours(int minutes) {
        String text = HdoFormat.hours(minutes);
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("minutes", minutes);
        entry.put("text", text);
        HOURS.add(entry);
        return text;
    }

    @AfterClass public static void writeFixture() throws IOException {
        Map<String, Object> content = new LinkedHashMap<>();
        content.put("about", "Vytváří HdoFormatTest (./gradlew testDebugUnitTest), neupravovat ručně. "
                + "demo/index.html musí dát totéž: node tools/check_demo.mjs");
        content.put("hours", HOURS);
        FIXTURE.writeIfAllRan(content);
    }

    /** Součet hodin NT v kartě dne (v demu hoursText). */
    @Test public void hours() {
        assertEquals("10 h", hours(600));
        assertEquals("10,5 h", hours(630));
        assertEquals("10,25 h", hours(615));
        assertEquals("0 h", hours(0));
        assertEquals("24 h", hours(1440));
    }

    /** Na dvě desetinná místa, polovina nahoru: 1 min je 0,0166… h. */
    @Test public void hoursRoundToHundredths() {
        assertEquals("0,02 h", hours(1));
        assertEquals("0,08 h", hours(5));
        assertEquals("0,42 h", hours(25));
        assertEquals("0,58 h", hours(35));
        assertEquals("7,33 h", hours(440));
        assertEquals("7,67 h", hours(460));
    }

    @Test public void dataOnlyUntil() {
        assertEquals("⚠ Data jen do 18. 12. – klepněte a obnovte",
                HdoFormat.dataOnlyUntil(LocalDate.of(2026, 12, 18), "klepněte a obnovte"));
    }
}
