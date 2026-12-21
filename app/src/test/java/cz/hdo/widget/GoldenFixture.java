package cz.hdo.widget;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import org.junit.Ignore;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.junit.rules.TestWatcher;
import org.junit.runner.Description;

/**
 * Zlatý soubor v app/src/test/fixtures: co spočítala Java, aby demo/index.html dalo totéž
 * (kontroluje {@code node tools/check_demo.mjs}). Testovací třída do něj zapisuje své scénáře
 * a soubor se přepíše po jejím doběhu, jen když proběhly všechny její testy (jeden test z IDE
 * by jinak soubor zkrátil).
 */
final class GoldenFixture {

    private final String fileName;
    private final Class<?> testClass;
    private int finished;

    GoldenFixture(String fileName, Class<?> testClass) {
        this.fileName = fileName;
        this.testClass = testClass;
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
     * Zapíše obsah (klíč → hodnota, pořadí podle mapy), když proběhly všechny testy třídy.
     * Hodnoty: null, String, Boolean, Number, Enum (jméno), Map (objekt), List (pole).
     */
    void writeIfAllRan(Map<String, ?> content) throws IOException {
        if (finished < testCount()) return;
        Path dir = Paths.get("src", "test");
        if (!Files.isDirectory(dir)) {
            throw new IllegalStateException("Testy běží mimo modul app (" + dir.toAbsolutePath() + "), zlatý soubor nejde zapsat");
        }
        Path file = dir.resolve("fixtures").resolve(fileName);
        Files.createDirectories(file.getParent());
        Files.write(file, layout(content).getBytes(StandardCharsets.UTF_8));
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
        StringBuilder b = new StringBuilder("{\n");
        int i = 0;
        for (Map.Entry<String, ?> e : content.entrySet()) {
            b.append("  ").append(json(e.getKey())).append(": ");
            Object v = e.getValue();
            if (v instanceof List && !((List<?>) v).isEmpty()) {
                b.append("[\n");
                int j = 0;
                for (Object item : (List<?>) v) {
                    b.append("    ").append(json(item)).append(++j < ((List<?>) v).size() ? ",\n" : "\n");
                }
                b.append("  ]");
            } else if (v instanceof Map && !((Map<?, ?>) v).isEmpty()) {
                b.append("{\n");
                int j = 0;
                for (Map.Entry<?, ?> item : ((Map<?, ?>) v).entrySet()) {
                    b.append("    ").append(json(String.valueOf(item.getKey()))).append(": ").append(json(item.getValue()))
                            .append(++j < ((Map<?, ?>) v).size() ? ",\n" : "\n");
                }
                b.append("  }");
            } else {
                b.append(json(v));
            }
            b.append(++i < content.size() ? ",\n" : "\n");
        }
        return b.append("}\n").toString();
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
        if (v instanceof Map) {
            StringBuilder b = new StringBuilder("{");
            for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) {
                if (b.length() > 1) b.append(", ");
                b.append(quote(String.valueOf(e.getKey()))).append(": ").append(json(e.getValue()));
            }
            return b.append('}').toString();
        }
        if (v instanceof List) {
            StringBuilder b = new StringBuilder("[");
            for (Object o : (List<?>) v) {
                if (b.length() > 1) b.append(", ");
                b.append(json(o));
            }
            return b.append(']').toString();
        }
        throw new IllegalArgumentException("Do JSON nejde: " + v.getClass());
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
