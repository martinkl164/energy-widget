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
 * <p>Klíče jsou v {@link HdoPrefs} (tam i proč se nemění); formát hodnot jsou ty, které ukládají
 * všechna dosavadní vydání, takže je aktualizace APK přečte: ani ten neměnit.
 */
final class ScheduleSource {

    /** Úložiště textových hodnot. */
    interface Storage {
        /** Uložená hodnota; null, pokud klíč chybí. */
        String get(String key);

        /** Uloží všechny hodnoty najednou. */
        void putAll(Map<String, String> values);
    }

    private final Storage storage;

    /**
     * Uložené řádky; null, dokud se úložiště poprvé nečte. Podle nich {@link #load} pozná, že už
     * načteno je, a úložiště pak už znovu nečte ani neparsuje.
     */
    private List<SignalRow> rows;
    /** EAN a zvolený signál; po načtení "" bez dat. */
    private String ean;
    private String selected;
    /** Rozvrh z {@link #rows} a {@link #selected}; null i po načtení, pokud zvolený signál nemá data. */
    private HdoSchedule schedule;

    ScheduleSource(Storage storage) {
        this.storage = storage;
    }

    /** Uloží nově stažená data. Zvolený signál zůstane, pokud v nich je; jinak se vybere první. */
    synchronized void saveDownload(String newEan, List<SignalRow> newRows) {
        load();
        List<String> names = SignalRow.signalNames(newRows);
        String newSelected = names.contains(selected) ? selected : (names.isEmpty() ? "" : names.get(0));

        Map<String, String> values = new LinkedHashMap<>();
        values.put(HdoPrefs.KEY_EAN, newEan);
        values.put(HdoPrefs.KEY_ROWS, toJson(newRows));
        values.put(HdoPrefs.KEY_SELECTED_SIGNAL, newSelected);
        storage.putAll(values);

        ean = newEan;
        rows = new ArrayList<>(newRows);
        selected = newSelected;
        rebuildSchedule();
    }

    /** Přepne widget na jiný signál. */
    synchronized void selectSignal(String signal) {
        load();
        storage.putAll(Collections.singletonMap(HdoPrefs.KEY_SELECTED_SIGNAL, signal));
        selected = signal;
        rebuildSchedule();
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
        ean = orEmpty(storage.get(HdoPrefs.KEY_EAN));
        selected = orEmpty(storage.get(HdoPrefs.KEY_SELECTED_SIGNAL));
        rows = parseRows(storage.get(HdoPrefs.KEY_ROWS));
        rebuildSchedule();
    }

    /** Rozvrh vždy odpovídá řádkům a zvolenému signálu: volat po každé změně kteréhokoli z nich. */
    private void rebuildSchedule() {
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
