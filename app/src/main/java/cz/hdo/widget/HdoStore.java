package cz.hdo.widget;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Map;

/**
 * Data uložená v telefonu (soubor „hdo“): EAN, stažené řádky od ČEZ a zvolený signál HDO
 * (čte a zapisuje je {@link ScheduleSource}), vzhled widgetu a poslední známá verze.
 * Aktualizace APK přes starou verzi soubor „hdo“ zachová: existující klíče ani jejich formát
 * proto neměnit, nové jen přidávat s výchozí hodnotou.
 */
public final class HdoStore {

    private static final String PREFS = "hdo";
    // EAN, stažené řádky a zvolený signál: klíče v ScheduleSource
    private static final String KEY_LATEST_VERSION = "latest_version";
    private static final String KEY_UPDATE_CHECKED_AT = "update_checked_at";
    private static final String KEY_WIDGET_STYLE = "widget_style";

    private HdoStore() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static ScheduleSource schedules;

    /**
     * Stažené časy a zvolený signál pro celý proces: widget i aplikace sdílí jednu instanci, takže se
     * uložená data parsují jen při prvním čtení a po uložení, ne při každém překreslení.
     */
    static synchronized ScheduleSource schedules(Context c) {
        if (schedules == null) schedules = new ScheduleSource(new PrefsStorage(prefs(c.getApplicationContext())));
        return schedules;
    }

    /** {@link ScheduleSource.Storage} nad souborem „hdo“. */
    private static final class PrefsStorage implements ScheduleSource.Storage {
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
            SharedPreferences.Editor e = prefs.edit();
            for (Map.Entry<String, String> v : values.entrySet()) e.putString(v.getKey(), v.getValue());
            e.apply();
        }
    }

    /** Vzhled widgetu zvolený v nabídce aplikace; bez volby původní {@link WidgetStyle#CLASSIC}. */
    static WidgetStyle widgetStyle(Context c) {
        return WidgetStyle.fromKey(prefs(c).getString(KEY_WIDGET_STYLE, ""));
    }

    static void saveWidgetStyle(Context c, WidgetStyle style) {
        prefs(c).edit().putString(KEY_WIDGET_STYLE, style.key).apply();
    }

    /** Nejnovější vydaná verze z poslední úspěšné kontroly; "" pokud ještě nebyla. */
    public static String latestVersion(Context c) {
        return prefs(c).getString(KEY_LATEST_VERSION, "");
    }

    /** Kdy naposledy proběhla úspěšná kontrola verze (ms); 0 pokud nikdy. */
    public static long updateCheckedAt(Context c) {
        return prefs(c).getLong(KEY_UPDATE_CHECKED_AT, 0);
    }

    /** Uloží výsledek úspěšné kontroly verze; po neúspěšné se nevolá, ať se to příště zkusí znovu. */
    public static void saveLatestVersion(Context c, String version, long checkedAtMs) {
        prefs(c).edit()
                .putString(KEY_LATEST_VERSION, version)
                .putLong(KEY_UPDATE_CHECKED_AT, checkedAtMs)
                .apply();
    }
}
