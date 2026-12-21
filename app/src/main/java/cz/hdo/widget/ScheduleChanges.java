package cz.hdo.widget;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Dny, kterým ČEZ změnil časy: nové stažení oproti tomu, co už v telefonu bylo.
 * ČEZ smí pásmo NT posunout kdykoliv, ani přes týden; widget ukazuje plán ze stažení,
 * a tak aspoň po dalším stažení řekne, že se plán změnil. Čistá Java bez Androidu.
 */
final class ScheduleChanges {

    private ScheduleChanges() {}

    /**
     * Pro každý signál dny od {@code from}, kdy má nové stažení jiné časy NT než staré.
     * Den, který ve starých datech chyběl, změna není (to jsou jen další dny dopředu).
     * Dny označené už dřív zůstanou, pokud jsou od {@code from} a nová data je mají:
     * druhé stažení téhož dne o změně nezapomene.
     */
    static Map<String, Set<LocalDate>> find(List<SignalRow> oldRows, List<SignalRow> newRows,
                                            Map<String, Set<LocalDate>> marked, LocalDate from) {
        Map<String, Map<LocalDate, boolean[]>> before = days(oldRows), after = days(newRows);
        Map<String, Set<LocalDate>> out = new TreeMap<>();
        for (Map.Entry<String, Map<LocalDate, boolean[]>> signal : after.entrySet()) {
            Map<LocalDate, boolean[]> old = before.get(signal.getKey());
            Set<LocalDate> kept = marked.get(signal.getKey());
            Set<LocalDate> changed = new TreeSet<>();
            for (Map.Entry<LocalDate, boolean[]> day : signal.getValue().entrySet()) {
                LocalDate d = day.getKey();
                if (d.isBefore(from)) continue;
                boolean[] was = old == null ? null : old.get(d);
                if (was != null && !Arrays.equals(was, day.getValue())) changed.add(d);
                if (kept != null && kept.contains(d)) changed.add(d);
            }
            if (!changed.isEmpty()) out.put(signal.getKey(), changed);
        }
        return out;
    }

    /** Signál → den → minuty NT; víc řádků pro stejný den se sloučí jako v {@link HdoSchedule#fromRows}. */
    private static Map<String, Map<LocalDate, boolean[]>> days(List<SignalRow> rows) {
        Map<String, Map<LocalDate, String>> casy = new LinkedHashMap<>();
        for (SignalRow r : rows) {
            casy.computeIfAbsent(r.signal, k -> new LinkedHashMap<>()).merge(r.date, r.casy, (a, b) -> a + "; " + b);
        }
        Map<String, Map<LocalDate, boolean[]>> out = new LinkedHashMap<>();
        casy.forEach((signal, byDate) -> {
            Map<LocalDate, boolean[]> parsed = new LinkedHashMap<>();
            byDate.forEach((d, text) -> parsed.put(d, HdoSchedule.parse(text)));
            out.put(signal, parsed);
        });
        return out;
    }
}
