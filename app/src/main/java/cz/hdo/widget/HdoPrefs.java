package cz.hdo.widget;

/**
 * Soubor „hdo“ v telefonu a všechny jeho klíče na jednom místě; píšou do něj {@link HdoStore}
 * a {@link ScheduleSource}. Nový klíč patří sem, ať se nestřetne s existujícím.
 *
 * <p>Aktualizace APK přes starou verzi soubor zachová: existující klíče ani jejich formát proto
 * neměnit, nové jen přidávat s výchozí hodnotou. {@code HdoPrefsTest} hlídá, že se žádný klíč
 * nezměnil a žádné dva nejsou stejné.
 */
final class HdoPrefs {

    static final String FILE = "hdo";

    // ScheduleSource: EAN, stažené řádky (JSON) a zvolený signál
    static final String KEY_EAN = "ean";
    static final String KEY_ROWS = "signals_json";
    static final String KEY_SELECTED_SIGNAL = "signal";
    // ScheduleSource: den posledního stažení ("2026-12-21") a dny se změněnými časy (JSON: signál → dny)
    static final String KEY_DOWNLOADED_ON = "downloaded_on";
    static final String KEY_CHANGED_DAYS = "changed_days";

    // HdoStore: kontrola verze a vzhled widgetu
    static final String KEY_LATEST_VERSION = "latest_version";
    static final String KEY_UPDATE_CHECKED_AT = "update_checked_at";
    static final String KEY_WIDGET_STYLE = "widget_style";

    private HdoPrefs() {}
}
