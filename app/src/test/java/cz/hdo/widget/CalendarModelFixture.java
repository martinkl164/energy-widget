package cz.hdo.widget;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.rules.TestRule;

/**
 * Zlatý soubor calendar-model.json: vstup každého scénáře (rozvrh, now) a vše, co z modelu čte obrazovka.
 * {@code node tools/check_demo.mjs} ověří, že demo/index.html dá totéž.
 */
final class CalendarModelFixture {

    private static final DateTimeFormatter NOW_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final GoldenFixture file;
    private final Map<String, Map<String, String>> schedules = new TreeMap<>();
    private final Map<HdoSchedule, String> scheduleNames = new IdentityHashMap<>();
    private final Map<String, Object> scenarios = new TreeMap<>();

    CalendarModelFixture(Class<?> testClass) {
        file = new GoldenFixture("calendar-model.json", testClass);
    }

    TestRule counter() {
        return file.counter();
    }

    /** Rozvrh pod jménem, pod kterým ho najde zlatý soubor; stejné jméno musí mít stejné časy. */
    HdoSchedule schedule(String name, Map<LocalDate, String> casyByDate) {
        Map<String, String> byIsoDate = new LinkedHashMap<>();
        casyByDate.forEach((day, casy) -> byIsoDate.put(day.toString(), casy));
        Map<String, String> before = schedules.putIfAbsent(name, byIsoDate);
        if (before != null && !before.equals(byIsoDate)) throw new IllegalArgumentException("Rozvrh " + name + " už má jiné časy");
        HdoSchedule s = new HdoSchedule(casyByDate);
        scheduleNames.put(s, name);
        return s;
    }

    /** {@link CalendarModel#of}, zapsané do zlatého souboru; s = null, nebo rozvrh z {@link #schedule}. */
    CalendarModel model(HdoSchedule s, LocalDateTime now) {
        return model(s, now, null, Collections.emptySet());
    }

    /** Totéž se dnem stažení (null neznámý) a dny se změněnými časy. */
    CalendarModel model(HdoSchedule s, LocalDateTime now, LocalDate downloadedOn, Set<LocalDate> changed) {
        CalendarModel m = CalendarModel.of(s, now, downloadedOn, changed);
        String schedule = s == null ? null : scheduleNames.get(s);
        if (s != null && schedule == null) throw new IllegalArgumentException("Rozvrh bez jména: použijte schedule(name, …)");
        List<String> changedIso = new ArrayList<>();
        for (LocalDate d : changed) changedIso.add(d.toString());
        Map<String, Object> scenario = new LinkedHashMap<>();
        scenario.put("schedule", schedule);
        scenario.put("now", NOW_FORMAT.format(now));
        scenario.put("downloadedOn", downloadedOn == null ? null : downloadedOn.toString());
        scenario.put("changed", changedIso);
        scenario.put("model", shown(m));
        scenarios.put(schedule + " " + NOW_FORMAT.format(now) + " " + downloadedOn + " " + changedIso, scenario);
        return m;
    }

    void write() throws IOException {
        Map<String, Object> content = new LinkedHashMap<>();
        content.put("schedules", schedules);
        content.put("scenarios", new ArrayList<>(scenarios.values()));
        file.writeIfAllRan(content);
    }

    /** Všechna pole modelu, i prázdná: obrazovka čte každé z nich. */
    private static Map<String, Object> shown(CalendarModel m) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("hasData", m.hasData);
        out.put("tone", m.tone);
        out.put("statusTitle", m.statusTitle);
        out.put("statusDetail", m.statusDetail);
        out.put("statusWarning", m.statusWarning);
        out.put("statusNotice", m.statusNotice);
        out.put("downloadOnTop", m.downloadOnTop);
        out.put("downloadTitle", m.downloadTitle);
        List<Object> days = new ArrayList<>();
        for (CalendarModel.Day d : m.days) {
            Map<String, Object> day = new LinkedHashMap<>();
            day.put("name", d.name);
            day.put("dayOfMonth", d.dayOfMonth);
            day.put("month", d.month);
            day.put("today", d.today);
            day.put("weekend", d.weekend);
            day.put("total", d.total);
            day.put("nowMinute", d.nowMinute);
            day.put("activeSegment", d.activeSegment);
            List<Object> segments = new ArrayList<>();
            for (Segment g : d.segments) segments.add(List.of(g.start, g.end));
            day.put("segments", segments);
            List<Object> chips = new ArrayList<>();
            for (CalendarModel.Chip c : d.chips) {
                Map<String, Object> chip = new LinkedHashMap<>();
                chip.put("label", c.label);
                chip.put("state", c.state);
                chips.add(chip);
            }
            day.put("chips", chips);
            days.add(day);
        }
        out.put("days", days);
        out.put("footText", m.footText);
        out.put("sourceText", m.sourceText);
        return out;
    }
}
