package cz.hdo.widget;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rozvrh nízkého tarifu (NT) po jednotlivých dnech, jak ho vrací ČEZ Distribuce:
 * pro každé datum text "casy", např. "00:00-06:00; 13:00-15:00".
 * Čistá Java bez Androidu, aby šla testovat. Nikdy není prázdný.
 */
public final class HdoSchedule {

    private static final int DAY_MINUTES = 24 * 60;
    private static final Pattern INTERVAL = Pattern.compile(
            "(\\d{1,2})[:.](\\d{2})\\s*[-–—]\\s*(\\d{1,2})[:.](\\d{2})");

    /** Pro každé datum 1440 minut, true = nízký tarif. */
    private final TreeMap<LocalDate, boolean[]> days = new TreeMap<>();

    HdoSchedule(Map<LocalDate, String> casyByDate) {
        if (casyByDate.isEmpty()) throw new IllegalArgumentException("Rozvrh bez dnů");
        for (Map.Entry<LocalDate, String> e : casyByDate.entrySet()) {
            days.put(e.getKey(), parse(e.getValue()));
        }
    }

    /** Rozvrh zvoleného signálu; null, pokud pro něj nejsou žádná data. Více řádků pro stejné datum se sloučí. */
    static HdoSchedule fromRows(List<SignalRow> rows, String signal) {
        Map<LocalDate, String> byDate = new LinkedHashMap<>();
        for (SignalRow r : rows) {
            if (r.signal.equals(signal)) byDate.merge(r.date, r.casy, (a, b) -> a + "; " + b);
        }
        return byDate.isEmpty() ? null : new HdoSchedule(byDate);
    }

    public boolean hasData(LocalDate date) {
        return days.containsKey(date);
    }

    /** Poslední den, pro který máme časy. */
    public LocalDate lastDate() {
        return days.lastKey();
    }

    /** Okamžik, kdy data přestanou platit (půlnoc po posledním dni). */
    public LocalDateTime validUntil() {
        return days.lastKey().plusDays(1).atStartOfDay();
    }

    /**
     * Půlnoc, od které chybí data: konec stažených dat, nebo začátek prvního
     * chybějícího dne mezi nimi. Volat pro now, jehož den data má.
     */
    public LocalDateTime dataEnd(LocalDateTime now) {
        LocalDate d = now.toLocalDate().plusDays(1);
        while (hasData(d)) d = d.plusDays(1);
        return d.atStartOfDay();
    }

    /** Volat jen pro den, pro který {@link #hasData} vrací true. */
    public boolean isLow(LocalDateTime t) {
        return days.get(t.toLocalDate())[HdoFormat.minuteOfDay(t)];
    }

    /**
     * Nejbližší okamžik (na celou minutu), kdy se tarif přepne.
     * null = do {@link #dataEnd} se nepřepne (dál data chybí).
     */
    public LocalDateTime nextSwitch(LocalDateTime now) {
        boolean current = isLow(now);
        LocalDateTime t = now.withSecond(0).withNano(0).plusMinutes(1);
        while (hasData(t.toLocalDate())) {
            if (isLow(t) != current) return t;
            t = t.plusMinutes(1);
        }
        return null;
    }

    /** Úseky NT daného dne; null, pokud pro den nemáme data. */
    public List<Segment> segments(LocalDate date) {
        boolean[] day = days.get(date);
        if (day == null) return null;
        List<Segment> out = new ArrayList<>();
        int i = 0;
        while (i < day.length) {
            if (!day[i]) { i++; continue; }
            int start = i;
            while (i < day.length && day[i]) i++;
            out.add(new Segment(start, i));
        }
        return out;
    }

    /** Intervaly NT pro daný den jako text, např. "00:00–06:00, 13:00–15:00". */
    public String describeDay(LocalDate date) {
        List<Segment> segs = segments(date);
        if (segs == null) return "neznámé";
        if (segs.isEmpty()) return "žádný NT";
        StringBuilder sb = new StringBuilder();
        for (Segment s : segs) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(s.label());
        }
        return sb.toString();
    }

    /** Převede "casy" na pole 1440 minut dne, true = nízký tarif. Prázdný text = celý den VT. */
    static boolean[] parse(String text) {
        boolean[] day = new boolean[DAY_MINUTES];
        if (text == null) return day;
        Matcher m = INTERVAL.matcher(text);
        while (m.find()) {
            int from = minutes(m.group(1), m.group(2));
            int to = minutes(m.group(3), m.group(4));
            if (from < to) {
                fill(day, from, to);
            } else if (from > to) { // přes půlnoc
                fill(day, from, DAY_MINUTES);
                fill(day, 0, to);
            }
        }
        return day;
    }

    /** Datum z API: "17.12.2026", "1.2.2026", "17.12.26" nebo "2026-12-17". */
    static LocalDate parseDate(String s) {
        s = s.trim();
        if (s.matches("\\d{4}-\\d{2}-\\d{2}.*")) return LocalDate.parse(s.substring(0, 10));
        String[] p = s.split("\\.");
        if (p.length < 3) throw new IllegalArgumentException("Neznámý formát data: " + s);
        int year = Integer.parseInt(p[2].trim().split("\\s")[0]);
        if (year < 100) year += 2000;
        return LocalDate.of(year, Integer.parseInt(p[1].trim()), Integer.parseInt(p[0].trim()));
    }

    private static int minutes(String h, String m) {
        int hh = Math.min(Integer.parseInt(h), 24);
        int mm = Math.min(Integer.parseInt(m), 59);
        return Math.min(hh * 60 + mm, DAY_MINUTES);
    }

    private static void fill(boolean[] day, int from, int to) {
        for (int i = from; i < to; i++) day[i] = true;
    }
}
