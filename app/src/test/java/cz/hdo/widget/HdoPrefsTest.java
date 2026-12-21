package cz.hdo.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.TreeMap;
import org.junit.Test;

public class HdoPrefsTest {

    /** Všechny klíče z {@link HdoPrefs}: konstanta → hodnota. */
    private static Map<String, String> keys() throws IllegalAccessException {
        Map<String, String> keys = new TreeMap<>();
        for (Field f : HdoPrefs.class.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) && f.getName().startsWith("KEY_")) {
                keys.put(f.getName(), (String) f.get(null));
            }
        }
        return keys;
    }

    /**
     * Klíče, které už vydání uložila do telefonu: aktualizace je musí přečíst, proto se nemění.
     * Nový klíč se sem jen přidá.
     */
    @Test public void storedKeysNeverChange() throws IllegalAccessException {
        Map<String, String> expected = new TreeMap<>();
        expected.put("KEY_EAN", "ean");
        expected.put("KEY_ROWS", "signals_json");
        expected.put("KEY_SELECTED_SIGNAL", "signal");
        expected.put("KEY_DOWNLOADED_ON", "downloaded_on");
        expected.put("KEY_CHANGED_DAYS", "changed_days");
        expected.put("KEY_LATEST_VERSION", "latest_version");
        expected.put("KEY_UPDATE_CHECKED_AT", "update_checked_at");
        expected.put("KEY_WIDGET_STYLE", "widget_style");
        assertEquals(expected, keys());
        assertEquals("hdo", HdoPrefs.FILE);
    }

    @Test public void noTwoKeysAreTheSame() throws IllegalAccessException {
        Map<String, String> byValue = new TreeMap<>();
        for (Map.Entry<String, String> k : keys().entrySet()) {
            String clash = byValue.put(k.getValue(), k.getKey());
            assertNull("\"" + k.getValue() + "\" v " + k.getKey() + " i " + clash, clash);
        }
    }
}
