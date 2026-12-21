package cz.hdo.widget;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Odkud jsou časy: stažené řádky od ČEZ, zvolený signál HDO a z nich sloučený rozvrh.
 * Data leží v úložišti klíč–hodnota ({@link Storage}); v aplikaci SharedPreferences, v testech mapa.
 *
 * <p>Uložená data se čtou a parsují jen při prvním čtení; po uložení drží modul nový stav sám,
 * takže widget a 30sekundové obnovení aplikace dostávají pořád tentýž rozvrh bez parsování JSONu.
 *
 * <p>Klíče a formát jsou ty, které ukládají všechna dosavadní vydání (soubor „hdo“): aktualizace APK
 * je musí přečíst, proto je neměnit.
 */
final class ScheduleSource {

    /** Úložiště textových hodnot. */
    interface Storage {
        /** Uložená hodnota; null, pokud klíč chybí. */
        String get(String key);

        /** Uloží všechny hodnoty najednou. */
        void putAll(Map<String, String> values);
    }

    private static final String KEY_EAN = "ean";
    private static final String KEY_ROWS = "signals_json";
    private static final String KEY_SELECTED_SIGNAL = "signal";

    private final Storage storage;

    /** Načtený stav; null, dokud se poprvé nečte (úložiště se pak už znovu nečte ani neparsuje). */
    private String ean;
    private List<SignalRow> rows;
    private String selected;
    private HdoSchedule schedule;

    ScheduleSource(Storage storage) {
        this.storage = storage;
    }

    /** Uloží nově stažená data. Zvolený signál zůstane, pokud v nich je; jinak se vybere první. */
    synchronized void saveDownload(String ean, List<SignalRow> newRows) {
        load();
        List<String> names = SignalRow.signalNames(newRows);
        String selected = names.contains(this.selected) ? this.selected : (names.isEmpty() ? "" : names.get(0));

        Map<String, String> values = new LinkedHashMap<>();
        values.put(KEY_EAN, ean);
        values.put(KEY_ROWS, toJson(newRows));
        values.put(KEY_SELECTED_SIGNAL, selected);
        storage.putAll(values);

        this.ean = ean;
        this.rows = new ArrayList<>(newRows);
        this.selected = selected;
        this.schedule = HdoSchedule.fromRows(this.rows, selected);
    }

    /** Přepne widget na jiný signál. */
    synchronized void selectSignal(String signal) {
        load();
        storage.putAll(Collections.singletonMap(KEY_SELECTED_SIGNAL, signal));
        this.selected = signal;
        this.schedule = HdoSchedule.fromRows(rows, signal);
    }

    /** Rozvrh zvoleného signálu; null, pokud ještě nic není stažené. */
    synchronized HdoSchedule schedule() {
        load();
        return schedule;
    }

    /** EAN, pro který jsou data stažená; "" bez dat. */
    synchronized String ean() {
        load();
        return ean;
    }

    /** Název signálu, který má widget ukazovat; "" bez dat. */
    synchronized String selectedSignal() {
        load();
        return selected;
    }

    /** Názvy signálů v uložených datech, abecedně. */
    synchronized List<String> signals() {
        load();
        return SignalRow.signalNames(rows);
    }

    /** Při prvním čtení načte a rozparsuje uložená data; potom už nic. */
    private void load() {
        if (rows != null) return;
        ean = orEmpty(storage.get(KEY_EAN));
        selected = orEmpty(storage.get(KEY_SELECTED_SIGNAL));
        rows = parseRows(storage.get(KEY_ROWS));
        schedule = HdoSchedule.fromRows(rows, selected);
    }

    private static String orEmpty(String s) {
        return s == null ? "" : s;
    }

    /** Uložené řádky (formát z {@link #toJson}); čte i datum starších vydání ("17.12.2026"). */
    private static List<SignalRow> parseRows(String json) {
        if (json == null) return new ArrayList<>();
        try {
            return SignalRow.listFromJson(new JSONArray(json));
        } catch (JSONException e) {
            return new ArrayList<>();
        }
    }

    private static String toJson(List<SignalRow> rows) {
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
        return json.toString();
    }
}
