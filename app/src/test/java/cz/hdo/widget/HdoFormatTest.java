package cz.hdo.widget;

import static org.junit.Assert.assertEquals;

import java.time.LocalDate;
import org.junit.Test;

public class HdoFormatTest {

    /** Součet hodin NT v kartě dne (v demu hoursText). */
    @Test public void hours() {
        assertEquals("10 h", HdoFormat.hours(600));
        assertEquals("10,5 h", HdoFormat.hours(630));
        assertEquals("10,25 h", HdoFormat.hours(615));
        assertEquals("0 h", HdoFormat.hours(0));
        assertEquals("24 h", HdoFormat.hours(1440));
    }

    @Test public void dataOnlyUntil() {
        assertEquals("⚠ Data jen do 18. 12. – klepněte a obnovte",
                HdoFormat.dataOnlyUntil(LocalDate.of(2026, 12, 18), "klepněte a obnovte"));
    }
}
