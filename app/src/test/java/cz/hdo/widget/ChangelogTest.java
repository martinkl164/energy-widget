package cz.hdo.widget;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

import org.junit.Test;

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

    /** Skutečný CHANGELOG.md: každé vydání má odrážky v obou jazycích a stejně mnoho. */
    @Test public void realChangelogHasMatchingCzechAndEnglish() throws IOException {
        String text = new String(Files.readAllBytes(Paths.get("..", Changelog.ASSET)), StandardCharsets.UTF_8);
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
