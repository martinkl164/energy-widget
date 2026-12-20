package cz.hdo.widget;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class FeedbackTest {

    @Test public void subjectWithAndWithoutVersion() {
        assertEquals("HDO widget 1.3.0: chyba nebo nápad", Feedback.subject("1.3.0"));
        assertEquals("HDO widget: chyba nebo nápad", Feedback.subject(""));
        assertEquals("HDO widget: chyba nebo nápad", Feedback.subject(null));
    }

    @Test public void bodyListsDetailsAndSkipsEmpty() {
        assertEquals("\n\n\n-- Údaje pro autora, můžete je nechat --\n"
                        + "Verze aplikace: 1.3.0\n"
                        + "Telefon: samsung SM-S911B\n",
                Feedback.body("1.3.0", " ", "samsung SM-S911B"));
    }

    @Test public void mailtoEncodesSpacesPlusNewlinesAndDiacritics() {
        assertEquals("mailto:support@hopsell.app?subject=HDO%20widget%3A%20n%C3%A1pad"
                        + "&body=Note%2B%0AA",
                Feedback.mailto("HDO widget: nápad", "Note+\nA"));
    }
}
