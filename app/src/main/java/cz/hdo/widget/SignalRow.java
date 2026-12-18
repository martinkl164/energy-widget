package cz.hdo.widget;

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

    /** Názvy signálů v datech, abecedně (např. bojler a topení mají každý svůj). */
    static List<String> signalNames(List<SignalRow> rows) {
        TreeSet<String> names = new TreeSet<>();
        for (SignalRow r : rows) names.add(r.signal);
        return new ArrayList<>(names);
    }
}
