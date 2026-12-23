package cz.hdo.widget;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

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

        /**
         * Uloží všechny hodnoty najednou.
         * @throws UncheckedIOException když je uložit nejde; platí pak dál ty původní
         */
        void putAll(Map<String, String> values);
    }

    private final Storage storage;
    /** Zavolá se po každé změně dat (stažení, jiný signál), až je uložená a mimo zámek: widget se má překreslit. */
    private final Runnable onChange;

    /**
     * Uložené řádky; null, dokud se úložiště poprvé nečte. Podle nich {@link #load} pozná, že už
     * načteno je, a úložiště pak už znovu nečte ani neparsuje.
     */
    private List<SignalRow> rows;
    /** EAN a zvolený signál; po načtení "" bez dat. */
    private String ean;
    private String selected;
    /** Den posledního stažení; null bez dat a u dat z vydání, která ho neukládala. */
    private LocalDate downloadedOn;
    /** Signál → dny, kterým poslední stažení změnilo časy ({@link ScheduleChanges}). */
    private Map<String, Set<LocalDate>> changedDays;
    /** Rozvrh z {@link #rows} a {@link #selected}; null i po načtení, pokud zvolený signál nemá data. */
    private HdoSchedule schedule;

    ScheduleSource(Storage storage, Runnable onChange) {
        this.storage = storage;
        this.onChange = onChange;
    }

    /** Bez posluchače změn. */
    ScheduleSource(Storage storage) {
        this(storage, () -> {});
    }

    /**
     * Uloží nově stažená data ze dne {@code today}. Zvolený signál zůstane, pokud v nich je; jinak se vybere první.
     * Pro stejný EAN porovná nové časy se starými a zapamatuje si dny, které ČEZ změnil ({@link ScheduleChanges}).
     * Když data nejde uložit, zůstanou původní.
     * @throws UncheckedIOException když je uložit nejde
     */
    void saveDownload(String newEan, List<SignalRow> newRows, LocalDate today) {
        store(newEan, newRows, today);
        onChange.run();
    }

    private synchronized void store(String newEan, List<SignalRow> newRows, LocalDate today) {
        load();
        List<String> names = SignalRow.signalNames(newRows);
        String newSelected = names.contains(selected) ? selected : (names.isEmpty() ? "" : names.get(0));
        Map<String, Set<LocalDate>> newChanged = newEan.equals(ean)
                ? ScheduleChanges.find(rows, newRows, changedDays, today)
                : new TreeMap<>(); // jiné odběrné místo: s jeho časy nemáme co porovnat

        Map<String, String> values = new LinkedHashMap<>();
        values.put(HdoPrefs.KEY_EAN, newEan);
        values.put(HdoPrefs.KEY_ROWS, toJson(newRows));
        values.put(HdoPrefs.KEY_SELECTED_SIGNAL, newSelected);
        values.put(HdoPrefs.KEY_DOWNLOADED_ON, today.toString());
        values.put(HdoPrefs.KEY_CHANGED_DAYS, changedToJson(newChanged));
        storage.putAll(values);

        ean = newEan;
        rows = new ArrayList<>(newRows);
        selected = newSelected;
        downloadedOn = today;
        changedDays = newChanged;
        rebuildSchedule();
    }

    /** Přepne widget na jiný signál. Když volbu nejde uložit, platí aspoň do konce procesu. */
    void selectSignal(String signal) {
        if (select(signal)) onChange.run();
    }

    /** @return false, když je signál už zvolený a nic se nezměnilo */
    private synchronized boolean select(String signal) {
        load();
        if (signal.equals(selected)) return false;
        try {
            storage.putAll(Collections.singletonMap(HdoPrefs.KEY_SELECTED_SIGNAL, signal));
        } catch (UncheckedIOException e) {
            // v telefonu není místo: signál se ukáže i tak
        }
        selected = signal;
        rebuildSchedule();
        return true;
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

    /** Den posledního stažení; null bez dat nebo u dat stažených starší verzí aplikace. */
    synchronized LocalDate downloadedOn() {
        load();
        return downloadedOn;
    }

    /** Dny zvoleného signálu, kterým poslední stažení změnilo časy, vzestupně; prázdné bez změn. */
    synchronized Set<LocalDate> changedDays() {
        load();
        Set<LocalDate> days = changedDays.get(selected);
        return days == null ? Collections.emptySet() : Collections.unmodifiableSet(days);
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
        downloadedOn = parseDate(storage.get(HdoPrefs.KEY_DOWNLOADED_ON));
        changedDays = parseChanged(storage.get(HdoPrefs.KEY_CHANGED_DAYS));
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

    private static LocalDate parseDate(String iso) {
        if (iso == null) return null;
        try {
            return LocalDate.parse(iso);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** Formát z {@link #changedToJson}: {"a1b4dp04": ["2026-12-24"]}; poškozená hodnota = žádné změny. */
    private static Map<String, Set<LocalDate>> parseChanged(String json) {
        Map<String, Set<LocalDate>> out = new TreeMap<>();
        if (json == null) return out;
        try {
            JSONObject o = new JSONObject(json);
            for (Iterator<String> it = o.keys(); it.hasNext(); ) {
                String signal = it.next();
                JSONArray days = o.getJSONArray(signal);
                Set<LocalDate> set = new TreeSet<>();
                for (int i = 0; i < days.length(); i++) {
                    LocalDate d = parseDate(days.optString(i, null));
                    if (d != null) set.add(d);
                }
                if (!set.isEmpty()) out.put(signal, set);
            }
        } catch (JSONException e) {
            return new TreeMap<>();
        }
        return out;
    }

    private static String changedToJson(Map<String, Set<LocalDate>> changed) {
        JSONObject json = new JSONObject();
        try {
            for (Map.Entry<String, Set<LocalDate>> e : changed.entrySet()) {
                JSONArray days = new JSONArray();
                for (LocalDate d : e.getValue()) days.put(d.toString());
                json.put(e.getKey(), days);
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return json.toString();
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
