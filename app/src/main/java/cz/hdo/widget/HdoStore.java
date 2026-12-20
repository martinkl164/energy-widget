package cz.hdo.widget;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Data uložená v telefonu: EAN, stažené řádky od ČEZ, zvolený signál HDO, vzhled widgetu
 * a poslední známá verze.
 * Aktualizace APK přes starou verzi soubor „hdo“ zachová: existující klíče ani jejich formát
 * proto neměnit, nové jen přidávat s výchozí hodnotou.
 */
public final class HdoStore {

    private static final String PREFS = "hdo";
    private static final String KEY_EAN = "ean";
    private static final String KEY_ROWS = "signals_json";
    private static final String KEY_SELECTED_SIGNAL = "signal";
    private static final String KEY_LATEST_VERSION = "latest_version";
    private static final String KEY_UPDATE_CHECKED_AT = "update_checked_at";
    private static final String KEY_WIDGET_STYLE = "widget_style";

    private HdoStore() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String ean(Context c) {
        return prefs(c).getString(KEY_EAN, "");
    }

    /** Název signálu, který má widget ukazovat. */
    public static String selectedSignal(Context c) {
        return prefs(c).getString(KEY_SELECTED_SIGNAL, "");
    }

    public static void saveSelectedSignal(Context c, String signal) {
        prefs(c).edit().putString(KEY_SELECTED_SIGNAL, signal).apply();
    }

    /** Vzhled widgetu zvolený v nabídce aplikace; bez volby původní {@link WidgetStyle#CLASSIC}. */
    static WidgetStyle widgetStyle(Context c) {
        return WidgetStyle.fromKey(prefs(c).getString(KEY_WIDGET_STYLE, ""));
    }

    static void saveWidgetStyle(Context c, WidgetStyle style) {
        prefs(c).edit().putString(KEY_WIDGET_STYLE, style.key).apply();
    }

    /** Uloží nově stažená data. Zvolený signál zůstane, pokud v nich je; jinak se vybere první. */
    public static void saveDownload(Context c, String ean, List<SignalRow> rows) {
        List<String> names = SignalRow.signalNames(rows);
        String current = selectedSignal(c);
        String selected = names.contains(current) ? current : (names.isEmpty() ? "" : names.get(0));

        JSONArray json = new JSONArray();
        try {
            for (SignalRow r : rows) {
                json.put(new JSONObject()
                        .put("signal", r.signal)
                        .put("datum", r.date.toString())
                        .put("casy", r.casy));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        prefs(c).edit()
                .putString(KEY_EAN, ean)
                .putString(KEY_ROWS, json.toString())
                .putString(KEY_SELECTED_SIGNAL, selected)
                .apply();
    }

    /** Uložené řádky (formát z {@link #saveDownload}). Čte i datum starší verze ("17.12.2026"). */
    public static List<SignalRow> rows(Context c) {
        try {
            return SignalRow.listFromJson(new JSONArray(prefs(c).getString(KEY_ROWS, "[]")));
        } catch (JSONException e) {
            return new ArrayList<>();
        }
    }

    /** Rozvrh pro zvolený signál; null, pokud ještě nic není stažené. */
    public static HdoSchedule load(Context c) {
        return HdoSchedule.fromRows(rows(c), selectedSignal(c));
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
