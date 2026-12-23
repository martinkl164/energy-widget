package cz.hdo.widget;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.AfterClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;

public class ChangelogTest {

    private static final String SAMPLE = String.join("\n",
            "# Changelog",
            "",
            "Intro with - not a bullet.",
            "- a bullet in the intro is ignored",
            "",
            "## Další verze (nevydáno)",
            "",
            "**Co je nového**",
            "- ještě nevydáno",
            "",
            "## 1.3.0 – 2026-12-05",
            "",
            "**Co je nového**",
            "- Dva vzhledy:",
            "  - **Ciferník**: tmavý",
            "  - **Odpočet**: světlý,",
            "    pokračuje na dalším řádku",
            "- Kód `0.0.0-dev` bez apostrofů",
            "",
            "Instalace: otevřete soubor.",
            "",
            "**What's new**",
            "- Two looks:",
            "  - **Ciferník** (dial)",
            "",
            "To update, open the file.",
            "",
            "## 1.0 – 2026-12-18",
            "",
            "The first build.");

    /** Nadpisy, které čtení bere (pomlčka i spojovník, verze X.Y), a mezi nimi takové, které vynechá. */
    private static final String HEADINGS = String.join("\n",
            "## 1.7.0", "**Co je nového**", "- bez data", "**What's new**", "- no date",
            "## 1.6.0 - 2026-12-21", "**Co je nového**", "- spojovník", "**What's new**", "- hyphen",
            "## 1.5.0 2026-12-21", "**Co je nového**", "- bez pomlčky", "**What's new**", "- no dash",
            "## 1.4.0 – 21. 12. 2026", "**Co je nového**", "- české datum", "**What's new**", "- Czech date",
            "## 1.3.0 – 2026-12-20 (oprava)", "**Co je nového**", "- text za datem", "**What's new**", "- text after the date",
            "## 1.0 – 2026-01-02", "**Co je nového**", "- X.Y", "**What's new**", "- X.Y");

    /** Co aplikace přečte, jde do app/src/test/fixtures/changelog.json; index.html (parseChanges) musí dát totéž. */
    private static final GoldenFixture FIXTURE =
            new GoldenFixture("changelog.json", ChangelogTest.class, "index.html", "tools/check_changelog.mjs");
    @Rule public final TestRule countsTests = FIXTURE.counter();

    @AfterClass public static void writeFixture() throws IOException {
        Map<String, Object> samples = new LinkedHashMap<>();
        samples.put("sample", Arrays.asList(SAMPLE.split("\n", -1)));
        samples.put("headings", Arrays.asList(HEADINGS.split("\n", -1)));
        Map<String, Object> content = new LinkedHashMap<>();
        content.put("samples", samples);
        putReleases(content, "sample", SAMPLE);
        putReleases(content, "headings", HEADINGS);
        putReleases(content, Changelog.ASSET, realChangelog());
        FIXTURE.writeIfAllRan(content);
    }

    /** Klíče „soubor cs“ a „soubor en“ nejvyšší úrovně: každé vydání má v souboru svůj řádek. */
    private static void putReleases(Map<String, Object> content, String source, String markdown) {
        content.put(source + " cs", releases(Changelog.parse(markdown, false)));
        content.put(source + " en", releases(Changelog.parse(markdown, true)));
    }

    private static List<Object> releases(List<Changelog.Release> releases) {
        List<Object> list = new ArrayList<>();
        for (Changelog.Release r : releases) {
            List<Object> items = new ArrayList<>();
            for (Changelog.Item item : r.items) {
                List<Object> bold = new ArrayList<>();
                for (int[] range : item.bold) bold.add(List.of(range[0], range[1]));
                Map<String, Object> i = new LinkedHashMap<>();
                i.put("level", item.level);
                i.put("text", item.text);
                i.put("bold", bold);
                items.add(i);
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("version", r.version);
            m.put("date", r.date);
            m.put("items", items);
            list.add(m);
        }
        return list;
    }

    @Test public void czechBulletsOfVersionedSectionsOnly() {
        List<Changelog.Release> releases = Changelog.parse(SAMPLE, false);
        assertEquals(1, releases.size());
        Changelog.Release r = releases.get(0);
        assertEquals("1.3.0", r.version);
        assertEquals("5. 12. 2026", r.date);
        assertEquals(4, r.items.size());
        assertEquals("Dva vzhledy:", r.items.get(0).text);
        assertEquals(0, r.items.get(0).level);
        assertEquals(1, r.items.get(1).level);
        assertEquals("Kód 0.0.0-dev bez apostrofů", r.items.get(3).text);
    }

    @Test public void boldRangesAndContinuationLines() {
        Changelog.Item odpocet = Changelog.parse(SAMPLE, false).get(0).items.get(2);
        assertEquals("Odpočet: světlý, pokračuje na dalším řádku", odpocet.text);
        assertEquals(1, odpocet.bold.size());
        assertArrayEquals(new int[] {0, 7}, odpocet.bold.get(0));
    }

    @Test public void englishBullets() {
        Changelog.Release r = Changelog.parse(SAMPLE, true).get(0);
        assertEquals(2, r.items.size());
        assertEquals("Ciferník (dial)", r.items.get(1).text);
    }

    @Test public void windowsLineEndings() {
        assertEquals(4, Changelog.parse(SAMPLE.replace("\n", "\r\n"), false).get(0).items.size());
    }

    @Test public void readsOnlyVersionAndIsoDateHeadings() {
        List<Changelog.Release> releases = Changelog.parse(HEADINGS, false);
        assertEquals(2, releases.size());
        assertEquals("1.6.0", releases.get(0).version);
        assertEquals("1.0", releases.get(1).version);
        assertEquals("2. 1. 2026", releases.get(1).date);
        assertEquals(List.of("## 1.7.0", "## 1.5.0 2026-12-21", "## 1.4.0 – 21. 12. 2026",
                        "## 1.3.0 – 2026-12-20 (oprava)"),
                Changelog.unreadableHeadings(HEADINGS));
    }

    /** Nadpis, který čtení vynechá, by připravil vydání o poznámky; „Další verze (nevydáno)“ je v pořádku. */
    @Test public void namesHeadingsItCannotRead() {
        assertEquals(List.of(), Changelog.unreadableHeadings(SAMPLE));
        for (String bad : List.of("## 1.7.0", "## 1.7.0 2026-12-30", "## 1.7.0 – 30. 12. 2026",
                "##1.7.0 – 2026-12-30", "### 1.7.0 – 2026-12-30", " ## 1.7.0 – 2026-12-30", "## Další verze")) {
            String text = SAMPLE.replace("## 1.3.0 – 2026-12-05", bad + "\n\n**Co je nového**\n- x\n\n## 1.3.0 – 2026-12-05");
            assertEquals(List.of(bad), Changelog.unreadableHeadings(text));
            assertEquals(List.of(bad), Changelog.unreadableHeadings(text.replace("\n", "\r\n")));
        }
    }

    /** Skutečný CHANGELOG.md: každý nadpis jde přečíst, se sekcí nevydaných změn i bez ní. */
    @Test public void realChangelogHasReadableHeadings() throws IOException {
        String text = realChangelog();
        String withUnreleased = text.replaceFirst("(?m)^## ", "## Další verze (nevydáno)\n\n**Co je nového**\n- x\n\n## ");
        for (String t : List.of(text, withUnreleased)) {
            List<String> bad = Changelog.unreadableHeadings(t);
            assertTrue("CHANGELOG.md: aplikace nepřečte nadpis " + bad
                    + ". Správně je „## X.Y.Z – RRRR-MM-DD“, nevydané změny patří pod „" + Changelog.UNRELEASED + "“.", bad.isEmpty());
        }
    }

    private static String realChangelog() throws IOException {
        return new String(Files.readAllBytes(Paths.get("..", Changelog.ASSET)), StandardCharsets.UTF_8);
    }

    /** Skutečný CHANGELOG.md: každé vydání má odrážky v obou jazycích a stejně mnoho. */
    @Test public void realChangelogHasMatchingCzechAndEnglish() throws IOException {
        String text = realChangelog();
        List<Changelog.Release> cs = Changelog.parse(text, false);
        List<Changelog.Release> en = Changelog.parse(text, true);
        assertFalse(cs.isEmpty());
        assertEquals(cs.size(), en.size());
        for (int i = 0; i < cs.size(); i++) {
            assertEquals(cs.get(i).version, en.get(i).version);
            assertEquals("bullets in " + cs.get(i).version, cs.get(i).items.size(), en.get(i).items.size());
        }
        assertTrue(cs.stream().anyMatch(r -> r.version.equals("1.3.0")));
    }
}
