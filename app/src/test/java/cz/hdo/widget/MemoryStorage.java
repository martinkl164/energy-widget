package cz.hdo.widget;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;

/** Úložiště v paměti pro testy {@link ScheduleSource}; v aplikaci je místo něj SharedPreferences. */
final class MemoryStorage implements ScheduleSource.Storage {
    final Map<String, String> values = new HashMap<>();
    /** V telefonu došlo místo: nic dalšího se neuloží. */
    boolean full;

    @Override public String get(String key) {
        return values.get(key);
    }

    @Override public void putAll(Map<String, String> changes) {
        if (full) throw new UncheckedIOException("v telefonu není místo", new IOException());
        values.putAll(changes);
    }
}
