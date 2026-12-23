package cz.hdo.widget;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Data uložená v telefonu (soubor {@link HdoPrefs#FILE}): EAN, stažené řádky od ČEZ a zvolený
 * signál HDO (čte a zapisuje je {@link ScheduleSource}), vzhled widgetu a poslední známá verze.
 * Klíče souboru a pravidlo, že se nemění, jsou v {@link HdoPrefs}.
 */
public final class HdoStore {

    private HdoStore() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(HdoPrefs.FILE, Context.MODE_PRIVATE);
    }

    private static ScheduleSource scheduleSource;

    /**
     * Stažené časy a zvolený signál pro celý proces: widget i aplikace sdílí jednu instanci, takže se
     * uložená data parsují jen při prvním čtení a po uložení, ne při každém překreslení. Každá změna
     * překreslí widgety, ať ji udělal kdokoli; na hlavním vlákně jako ostatní překreslení, ať starší nepřepíše novější.
     */
    static synchronized ScheduleSource scheduleSource(Context c) {
        if (scheduleSource == null) {
            Context app = c.getApplicationContext();
            Handler main = new Handler(Looper.getMainLooper());
            scheduleSource = new ScheduleSource(new PrefsStorage(prefs(app)), () -> main.post(() -> HdoWidget.updateAll(app)));
        }
        return scheduleSource;
    }

    /** {@link ScheduleSource.Storage} nad souborem „hdo“. */
    static final class PrefsStorage implements ScheduleSource.Storage {
        private final SharedPreferences prefs;

        PrefsStorage(SharedPreferences prefs) {
            this.prefs = prefs;
        }

        @Override
        public String get(String key) {
            return prefs.getString(key, null);
        }

        @Override
        public void putAll(Map<String, String> values) {
            Map<String, String> before = new HashMap<>();
            for (String key : values.keySet()) before.put(key, get(key));
            // commit, ne apply: o neuložených časech se uživatel musí dozvědět a po stažení může proces hned skončit
            if (edit(values).commit()) return;
            // Android nechá neuložené hodnoty v paměti a další zápis by je na disk dostal: vrátit původní
            edit(before).apply();
            throw new UncheckedIOException("časy nejde uložit do telefonu", new IOException());
        }

        /** Hodnota null klíč smaže. */
        private SharedPreferences.Editor edit(Map<String, String> values) {
            SharedPreferences.Editor e = prefs.edit();
            for (Map.Entry<String, String> v : values.entrySet()) {
                if (v.getValue() == null) e.remove(v.getKey());
                else e.putString(v.getKey(), v.getValue());
            }
            return e;
        }
    }

    /** Vzhled widgetu zvolený v nabídce aplikace; bez volby původní {@link WidgetStyle#CLASSIC}. */
    static WidgetStyle widgetStyle(Context c) {
        return WidgetStyle.fromKey(prefs(c).getString(HdoPrefs.KEY_WIDGET_STYLE, ""));
    }

    static void saveWidgetStyle(Context c, WidgetStyle style) {
        prefs(c).edit().putString(HdoPrefs.KEY_WIDGET_STYLE, style.key).apply();
    }

    /** Nejnovější vydaná verze z poslední úspěšné kontroly; "" pokud ještě nebyla. */
    public static String latestVersion(Context c) {
        return prefs(c).getString(HdoPrefs.KEY_LATEST_VERSION, "");
    }

    /** Kdy naposledy proběhla úspěšná kontrola verze (ms); 0 pokud nikdy. */
    public static long updateCheckedAt(Context c) {
        return prefs(c).getLong(HdoPrefs.KEY_UPDATE_CHECKED_AT, 0);
    }

    /** Uloží výsledek úspěšné kontroly verze; po neúspěšné se nevolá, ať se to příště zkusí znovu. */
    public static void saveLatestVersion(Context c, String version, long checkedAtMs) {
        prefs(c).edit()
                .putString(HdoPrefs.KEY_LATEST_VERSION, version)
                .putLong(HdoPrefs.KEY_UPDATE_CHECKED_AT, checkedAtMs)
                .apply();
    }
}
