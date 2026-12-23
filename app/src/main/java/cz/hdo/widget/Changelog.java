package cz.hdo.widget;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Poznámky k vydáním z CHANGELOG.md. Aplikace soubor nese v assets (app/build.gradle ho tam
 * kopíruje) a stejná pravidla čte i stránka projektu (index.html).
 *
 * <p>Bere jen sekce „## X.Y.Z – RRRR-MM-DD“ a z nich odrážky pod „**Co je nového**“ (česky)
 * nebo „**What's new**“ (anglicky). Sekce bez verze (např. „## Další verze (nevydáno)“)
 * a věty mimo odrážky (návod k instalaci) jsou jen pro vydání na GitHubu.
 */
final class Changelog {

    /** Jméno souboru v assets. */
    static final String ASSET = "CHANGELOG.md";

    /** Nadpis změn, které ještě nevyšly; jediný nadpis sekce bez verze. */
    static final String UNRELEASED = "## Další verze (nevydáno)";

    private static final String CZECH = "**Co je nového**";
    private static final String ENGLISH = "**What's new**";
    private static final Pattern HEADING =
            Pattern.compile("^## (\\d+\\.\\d+(?:\\.\\d+)?) [–-] (\\d{4})-(\\d{2})-(\\d{2})$");
    private static final Pattern BULLET = Pattern.compile("^( *)- (.+)$");
    private static final Pattern INLINE = Pattern.compile("\\*\\*(.+?)\\*\\*|`([^`]+)`");

    private Changelog() {}

    /** Jedno vydání: verze, datum „20. 12. 2026“ a odrážky v pořadí ze souboru. */
    static final class Release {
        final String version;
        final String date;
        final List<Item> items;

        Release(String version, String date, List<Item> items) {
            this.version = version;
            this.date = date;
            this.items = Collections.unmodifiableList(items);
        }
    }

    /** Odrážka: úroveň 0 hlavní, 1 vnořená. Text bez značek, tučné úseky v {@link #bold}. */
    static final class Item {
        final int level;
        final String text;
        /** Dvojice [začátek, konec) tučných úseků v {@link #text}. */
        final List<int[]> bold;

        Item(int level, String markdown) {
            this.level = level;
            List<int[]> ranges = new ArrayList<>();
            StringBuilder plain = new StringBuilder();
            Matcher m = INLINE.matcher(markdown);
            int last = 0;
            while (m.find()) {
                plain.append(markdown, last, m.start());
                if (m.group(1) != null) {
                    int start = plain.length();
                    plain.append(m.group(1));
                    ranges.add(new int[] {start, plain.length()});
                } else {
                    plain.append(m.group(2)); // `kód` jen bez zpětných apostrofů
                }
                last = m.end();
            }
            plain.append(markdown.substring(last));
            this.text = plain.toString();
            this.bold = Collections.unmodifiableList(ranges);
        }
    }

    /** Vydání od nejnovějšího (jak jdou v souboru); vydání bez odrážek v daném jazyce vynechá. */
    static List<Release> parse(String markdown, boolean english) {
        List<Release> releases = new ArrayList<>();
        String version = null, date = null;
        List<Item> items = new ArrayList<>();
        boolean inLanguage = false;
        for (String raw : markdown.split("\r?\n", -1)) {
            String line = raw.replaceAll("\\s+$", "");
            if (line.startsWith("## ")) {
                if (version != null && !items.isEmpty()) releases.add(new Release(version, date, items));
                Matcher h = HEADING.matcher(line);
                version = h.matches() ? h.group(1) : null;
                date = h.matches() ? czechDate(h.group(2), h.group(3), h.group(4)) : null;
                items = new ArrayList<>();
                inLanguage = false;
                continue;
            }
            if (version == null) continue;
            if (line.equals(CZECH)) { inLanguage = !english; continue; }
            if (line.equals(ENGLISH)) { inLanguage = english; continue; }
            if (!inLanguage) continue;
            Matcher b = BULLET.matcher(line);
            if (b.matches()) {
                items.add(new Item(b.group(1).length() >= 2 ? 1 : 0, b.group(2).trim()));
            } else if (!line.isEmpty() && Character.isWhitespace(line.charAt(0)) && !items.isEmpty()) {
                // odsazený řádek pokračuje předchozí odrážku; věty bez odsazení (návod k instalaci) vynechá
                Item prev = items.remove(items.size() - 1);
                items.add(new Item(prev.level, markdownOf(prev) + " " + line.trim()));
            }
        }
        if (version != null && !items.isEmpty()) releases.add(new Release(version, date, items));
        return releases;
    }

    /**
     * Nadpisy sekcí, které {@link #parse} vynechá, i když nejde o {@link #UNRELEASED}: vydání by přišlo
     * o poznámky. Patří sem i překlepy v úrovni nebo mezerách („##1.7.0“, „### 1.7.0“).
     */
    static List<String> unreadableHeadings(String markdown) {
        List<String> bad = new ArrayList<>();
        for (String raw : markdown.split("\r?\n", -1)) {
            String line = raw.replaceAll("\\s+$", "");
            if (line.trim().startsWith("##") && !line.equals(UNRELEASED) && !HEADING.matcher(line).matches()) bad.add(line);
        }
        return bad;
    }

    /** Zpět na markdown, aby šlo k odrážce připojit další řádek a tučné úseky zůstaly. */
    private static String markdownOf(Item item) {
        StringBuilder sb = new StringBuilder(item.text);
        for (int i = item.bold.size() - 1; i >= 0; i--) {
            int[] r = item.bold.get(i);
            sb.insert(r[1], "**").insert(r[0], "**");
        }
        return sb.toString();
    }

    /** „2026“, „12“, „05“ → „5. 12. 2026“. */
    private static String czechDate(String year, String month, String day) {
        return Integer.parseInt(day) + ". " + Integer.parseInt(month) + ". " + year;
    }
}
