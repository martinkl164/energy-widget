package cz.hdo.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DownloadInputTest {
    private static final String EAN_MSG =
            "EAN má 18 číslic a začíná 8591824… Najdete ho na faktuře nebo ve smlouvě.";
    private static final String CODE_MSG = "Opište kód z obrázku.";

    @Test public void validInputIsNormalized() {
        DownloadInput in = DownloadInput.check("859182400123456789", "  ab12 ");
        assertTrue(in.isValid());
        assertEquals("859182400123456789", in.ean);
        assertEquals("ab12", in.captcha);
        assertNull(in.error);
    }

    @Test public void spacesInsideEanAreStripped() {
        DownloadInput in = DownloadInput.check(" 859182 400123 456789\n", "x");
        assertTrue(in.isValid());
        assertEquals("859182400123456789", in.ean);
    }

    @Test public void shortEanIsRejected() {
        DownloadInput in = DownloadInput.check("85918240012345678", "x");
        assertEquals(EAN_MSG, in.error);
    }

    @Test public void nonNumericEanIsRejected() {
        assertEquals(EAN_MSG, DownloadInput.check("85918240012345678a", "x").error);
        assertEquals(EAN_MSG, DownloadInput.check("", "x").error);
    }

    @Test public void emptyCodeIsRejected() {
        assertEquals(CODE_MSG, DownloadInput.check("859182400123456789", "").error);
        assertEquals(CODE_MSG, DownloadInput.check("859182400123456789", "   ").error);
    }

    @Test public void eanIsCheckedBeforeCode() {
        assertEquals(EAN_MSG, DownloadInput.check("123", "").error);
    }
}
