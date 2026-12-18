package cz.hdo.widget;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** Jeden řádek odpovědi ČEZ: časy NT ("casy") jednoho signálu HDO pro jedno datum. */
final class SignalRow {
    final String signal;
    final LocalDate date;
    final String casy;

    SignalRow(String signal, LocalDate date, String casy) {
        this.signal = signal;
        this.date = date;
        this.casy = casy;
    }

    /**
     * Řádek {signal, datum, casy}, jak ho vrací ČEZ i jak ho ukládá {@link HdoStore}.
     * @throws RuntimeException při nečitelném datu
     */
    static SignalRow fromJson(JSONObject o) {
        return new SignalRow(o.optString("signal", ""),
                CezApi.parseDate(o.optString("datum", "")),
                o.optString("casy", ""));
    }

    /** Řádky z pole JSON; řádky s nečitelným datem přeskočí. */
    static List<SignalRow> listFromJson(JSONArray array) {
        List<SignalRow> rows = new ArrayList<>();
        if (array == null) return rows;
        for (int i = 0; i < array.length(); i++) {
            JSONObject o = array.optJSONObject(i);
            if (o == null) continue;
            try {
                rows.add(fromJson(o));
            } catch (RuntimeException ignored) {
                // nečitelné datum
            }
        }
        return rows;
    }

    /** Názvy signálů v datech, abecedně (např. bojler a topení mají každý svůj). */
    static List<String> signalNames(List<SignalRow> rows) {
        TreeSet<String> names = new TreeSet<>();
        for (SignalRow r : rows) names.add(r.signal);
        return new ArrayList<>(names);
    }
}
