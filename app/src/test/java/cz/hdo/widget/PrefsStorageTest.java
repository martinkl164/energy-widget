package cz.hdo.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import android.content.SharedPreferences;

import java.io.UncheckedIOException;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Test;

/** Uložení do SharedPreferences, které při neúspěšném commit nechají nové hodnoty v paměti jako Android. */
public class PrefsStorageTest {

    /** Co vidí aplikace a co je opravdu na disku; další úspěšný zápis uloží všechno z paměti. */
    private final Map<String, String> memory = new HashMap<>();
    private Map<String, String> disk = new HashMap<>();
    private boolean full;

    private final HdoStore.PrefsStorage storage = new HdoStore.PrefsStorage(preferences());

    @Test
    public void savesAllValues() {
        storage.putAll(values("1", "a"));
        assertEquals("1", storage.get("ean"));
        assertEquals(values("1", "a"), disk);
    }

    @Test
    public void failedSaveDoesNotReturnWithTheNextOne() {
        storage.putAll(Collections.singletonMap("ean", "1"));
        full = true;
        assertThrows(UncheckedIOException.class, () -> storage.putAll(values("2", "b")));
        assertEquals("1", storage.get("ean"));
        assertNull(storage.get("rows"));

        full = false;
        storage.putAll(Collections.singletonMap("signal", "TOPENI"));
        Map<String, String> expected = new HashMap<>();
        expected.put("ean", "1");
        expected.put("signal", "TOPENI");
        assertEquals(expected, disk);
    }

    private static Map<String, String> values(String ean, String rows) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("ean", ean);
        values.put("rows", rows);
        return values;
    }

    private SharedPreferences preferences() {
        return fake(SharedPreferences.class, (method, args) -> {
            switch (method) {
                case "getString": return memory.getOrDefault((String) args[0], (String) args[1]);
                case "edit": return editor();
                default: throw new UnsupportedOperationException(method);
            }
        });
    }

    private SharedPreferences.Editor editor() {
        Map<String, String> changes = new HashMap<>(); // null = smazat
        SharedPreferences.Editor[] self = new SharedPreferences.Editor[1];
        self[0] = fake(SharedPreferences.Editor.class, (method, args) -> {
            switch (method) {
                case "putString": changes.put((String) args[0], (String) args[1]); return self[0];
                case "remove": changes.put((String) args[0], null); return self[0];
                case "commit": return write(changes);
                case "apply": write(changes); return null;
                default: throw new UnsupportedOperationException(method);
            }
        });
        return self[0];
    }

    private boolean write(Map<String, String> changes) {
        changes.forEach((key, value) -> {
            if (value == null) memory.remove(key); else memory.put(key, value);
        });
        if (!full) disk = new HashMap<>(memory);
        return !full;
    }

    private interface Calls { Object call(String method, Object[] args); }

    private static <T> T fake(Class<T> type, Calls calls) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type},
                (proxy, method, args) -> calls.call(method.getName(), args)));
    }
}
