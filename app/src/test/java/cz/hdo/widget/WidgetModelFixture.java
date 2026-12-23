package cz.hdo.widget;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.rules.TestRule;

/**
 * Zlatý soubor widget-model.json: vstup každého scénáře testů (rozvrh, now, vzhled, tvar) se všemi poli modelu,
 * která čte vykreslení, a tvar pro každý rozměr. {@code node tools/check_demo.mjs} ověří, že demo/index.html dá totéž.
 * Scénáře se zapisují podle vstupu, takže stejný vstup z více testů je v souboru jednou.
 */
final class WidgetModelFixture {

    /** Pole modelu, která jsou jeho vstupem, ne tím, co widget ukáže. */
    private static final Set<String> INPUTS = Set.of("look", "form");
    private static final DateTimeFormatter NOW_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final GoldenFixture file;
    private final Map<String, Map<String, String>> schedules = new TreeMap<>();
    private final Map<HdoSchedule, String> scheduleNames = new IdentityHashMap<>();
    private final Map<String, Object> forms = new TreeMap<>();
    private final Map<String, Object> scenarios = new TreeMap<>();

    WidgetModelFixture(Class<?> testClass) {
        file = new GoldenFixture("widget-model.json", testClass);
    }

    /** Pravidlo pro pole s {@code @Rule}: soubor se zapíše, jen když proběhly všechny testy. */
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

    /** {@link WidgetModel#of}, zapsané do zlatého souboru; s = null, nebo rozvrh z {@link #schedule}. */
    WidgetModel model(WidgetStyle look, WidgetModel.Form f, HdoSchedule s, LocalDateTime now) {
        WidgetModel m = WidgetModel.of(look, f, s, TariffStatus.of(s, now), now);
        String schedule = s == null ? null : scheduleNames.get(s);
        if (s != null && schedule == null) throw new IllegalArgumentException("Rozvrh bez jména: použijte schedule(name, …)");
        Map<String, Object> scenario = new LinkedHashMap<>();
        scenario.put("look", look);
        scenario.put("form", f);
        scenario.put("schedule", schedule);
        scenario.put("now", NOW_FORMAT.format(now));
        scenario.put("model", shownFields(m));
        scenarios.put(look + " " + f + " " + schedule + " " + NOW_FORMAT.format(now), scenario);
        return m;
    }

    /** {@link WidgetModel#form} při běžném písmu, zapsané do zlatého souboru. */
    WidgetModel.Form form(WidgetStyle look, int widthDp, int heightDp) {
        return form(look, widthDp, heightDp, 1f);
    }

    /** {@link WidgetModel#form}, zapsané do zlatého souboru. */
    WidgetModel.Form form(WidgetStyle look, int widthDp, int heightDp, float fontScale) {
        WidgetModel.Form f = WidgetModel.form(look, widthDp, heightDp, fontScale);
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("look", look);
        entry.put("widthDp", widthDp);
        entry.put("heightDp", heightDp);
        entry.put("fontScale", fontScale);
        entry.put("form", f);
        forms.put(look + " " + widthDp + " " + heightDp + " " + fontScale, entry);
        return f;
    }

    /** Zapíše soubor, když proběhly všechny testy (volat z {@code @AfterClass}). */
    void write() throws IOException {
        Map<String, Object> content = new LinkedHashMap<>();
        content.put("fields", modelFields());
        content.put("schedules", schedules);
        content.put("forms", new ArrayList<>(forms.values()));
        content.put("scenarios", new ArrayList<>(scenarios.values()));
        file.writeIfAllRan(content);
    }

    /** Pole, která čte vykreslení (všechna kromě vstupů), s výchozí hodnotou jejich typu. */
    private static Map<String, Object> modelFields() {
        Map<String, Object> fields = new LinkedHashMap<>();
        for (Field field : WidgetModel.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic() || INPUTS.contains(field.getName())) continue;
            Class<?> t = field.getType();
            fields.put(field.getName(), t == boolean.class ? Boolean.FALSE : t.isPrimitive() ? (Object) 0 : null);
        }
        return fields;
    }

    /** Pole modelu bez výchozích hodnot (null, false, 0), ať je soubor krátký. */
    private static Map<String, Object> shownFields(WidgetModel m) {
        Map<String, Object> shown = new LinkedHashMap<>();
        try {
            for (String name : modelFields().keySet()) {
                Field field = WidgetModel.class.getDeclaredField(name);
                field.setAccessible(true);
                Object v = field.get(m);
                boolean isDefault = v == null || Boolean.FALSE.equals(v) || v instanceof Number && ((Number) v).doubleValue() == 0;
                if (!isDefault) shown.put(name, v instanceof WidgetModel.DayPicture ? dayPicture((WidgetModel.DayPicture) v) : v);
            }
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        return shown;
    }

    /** Úseky jako dvojice [začátek, konec] v minutách, stejně jako v calendar-model.json. */
    private static Map<String, Object> dayPicture(WidgetModel.DayPicture day) {
        List<Object> segments = new ArrayList<>();
        for (Segment g : day.segments) segments.add(List.of(g.start, g.end));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("segments", segments);
        m.put("nowMinute", day.nowMinute);
        m.put("spoken", day.spoken);
        return m;
    }
}
