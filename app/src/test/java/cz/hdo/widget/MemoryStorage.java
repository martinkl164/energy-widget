package cz.hdo.widget;

import java.util.HashMap;
import java.util.Map;

/** Úložiště v paměti pro testy {@link ScheduleSource}; v aplikaci je místo něj SharedPreferences. */
final class MemoryStorage implements ScheduleSource.Storage {
    final Map<String, String> values = new HashMap<>();

    @Override public String get(String key) {
        return values.get(key);
    }

    @Override public void putAll(Map<String, String> changes) {
        values.putAll(changes);
    }
}
