package cz.hdo.widget;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Ignore;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.junit.rules.TestWatcher;
import org.junit.runner.Description;

/**
 * Zlatý soubor v app/src/test/fixtures: co spočítala Java, aby stránka s přepisem dala totéž
 * (demo/index.html kontroluje {@code node tools/check_demo.mjs}, index.html {@code node tools/check_changelog.mjs}).
 * Testovací třída do něj zapisuje své scénáře a soubor se přepíše po jejím doběhu, jen když proběhly
 * všechny její testy (jeden test z IDE by jinak soubor zkrátil).
 */
final class GoldenFixture {

    private final String fileName;
    private final Class<?> testClass;
    private final String page;
    private final String check;
    private int finished;

    /** Zlatý soubor pro simulátor. */
    GoldenFixture(String fileName, Class<?> testClass) {
        this(fileName, testClass, "demo/index.html", "tools/check_demo.mjs");
    }

    /**
     * @param page  stránka s přepisem
     * @param check skript, který ji porovná
     */
    GoldenFixture(String fileName, Class<?> testClass, String page, String check) {
        this.fileName = fileName;
        this.testClass = testClass;
        this.page = page;
        this.check = check;
    }

    /** Pravidlo, které počítá doběhlé testy; patří do pole s {@code @Rule}. */
    TestRule counter() {
        return new TestWatcher() {
            @Override protected void finished(Description description) {
                finished++;
            }
        };
    }

    /**
     * Zapíše obsah (klíč → hodnota, pořadí podle mapy) pod řádek „about“, když proběhly všechny testy třídy.
     * Hodnoty: null, String, Boolean, Number, Enum (jméno), Map (objekt), List (pole).
     */
    void writeIfAllRan(Map<String, ?> content) throws IOException {
        if (finished < testCount()) return;
        Map<String, Object> all = new LinkedHashMap<>();
        all.put("about", "Vytváří " + testClass.getSimpleName() + " (./gradlew testDebugUnitTest), neupravovat ručně. "
                + page + " musí dát totéž: node " + check);
        all.putAll(content);
        Path dir = Paths.get("src", "test");
        if (!Files.isDirectory(dir)) {
            throw new IllegalStateException("Testy běží mimo modul app (" + dir.toAbsolutePath() + "), zlatý soubor nejde zapsat");
        }
        Path file = dir.resolve("fixtures").resolve(fileName);
        Files.createDirectories(file.getParent());
        Files.write(file, layout(all).getBytes(StandardCharsets.UTF_8));
    }

    private long testCount() {
        long n = 0;
        for (Method m : testClass.getMethods()) {
            if (m.isAnnotationPresent(Test.class) && !m.isAnnotationPresent(Ignore.class)) n++;
        }
        return n;
    }

    /** Klíče nejvyšší úrovně pod sebou; položky polí a map po řádcích, aby byl rozdíl v gitu čitelný. */
    private static String layout(Map<String, ?> content) {
        List<String> lines = new ArrayList<>();
        content.forEach((key, v) -> lines.add(quote(key) + ": "
                + (items(v).isEmpty() ? json(v) : join(v, items(v), ",\n    ", "\n    ", "\n  "))));
        return "{\n  " + String.join(",\n  ", lines) + "\n}\n";
    }

    private static String json(Object v) {
        if (v == null) return "null";
        if (v instanceof String) return quote((String) v);
        if (v instanceof Boolean) return v.toString();
        if (v instanceof Enum) return quote(((Enum<?>) v).name());
        if (v instanceof Float || v instanceof Double) {
            double d = ((Number) v).doubleValue();
            if (d == Math.rint(d) && !Double.isInfinite(d)) return Long.toString((long) d);
            return v.toString();
        }
        if (v instanceof Number) return v.toString();
        if (v instanceof Map || v instanceof List) return join(v, items(v), ", ", "", "");
        throw new IllegalArgumentException("Do JSON nejde: " + v.getClass());
    }

    /** Položky pole nebo mapy jako JSON ("klíč": hodnota); u jiných hodnot žádné. */
    private static List<String> items(Object v) {
        List<String> items = new ArrayList<>();
        if (v instanceof List) for (Object o : (List<?>) v) items.add(json(o));
        if (v instanceof Map) ((Map<?, ?>) v).forEach((k, o) -> items.add(quote(String.valueOf(k)) + ": " + json(o)));
        return items;
    }

    private static String join(Object v, List<String> items, String separator, String afterOpen, String beforeClose) {
        boolean list = v instanceof List;
        return (list ? "[" : "{") + afterOpen + String.join(separator, items) + beforeClose + (list ? "]" : "}");
    }

    /** Řídicí a neviditelné znaky (U+00A0, U+2060) jako \\uXXXX, ať jsou v souboru vidět; čeština zůstane. */
    private static String quote(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c == '\n') b.append("\\n");
            else if (c < 0x20 || Character.isSpaceChar(c) && c != ' ' || Character.getType(c) == Character.FORMAT) {
                b.append(String.format("\\u%04x", (int) c));
            } else b.append(c);
        }
        return b.append('"').toString();
    }
}
