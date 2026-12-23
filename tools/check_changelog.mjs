// Checks that the project page (index.html) reads the changelog like the app (Changelog.java).
//
// ChangelogTest writes app/src/test/fixtures/changelog.json: its samples (as lines) and what the app reads from
// them and from the real CHANGELOG.md, in Czech and English. This script runs the page's reader (between
// "#region changelog" and "#endregion changelog" in its script) in Node on the same texts and names every difference.
//
// Usage (from the repo root, after ./gradlew testDebugUnitTest):  node tools/check_changelog.mjs [repo dir, default .]
import { compare, loadRegion, printable, readFixture, readText } from "./golden.mjs";

const page = loadRegion("index.html", "changelog", ["parseChanges", "inline"]);
const fixture = readFixture("changelog.json");
const failures = [];

/** The HTML the page shows for a bullet → the app's terms: plain text and [start, end) of its bold parts. */
function plain(html) {
  const ENTITIES = { "&amp;": "&", "&lt;": "<", "&gt;": ">", "&quot;": '"' };
  let text = "";
  const bold = [];
  for (const token of html.match(/<[^>]*>|&\w+;|[^<&]+/g) ?? []) {
    if (token === "<b>") bold.push([text.length]);
    else if (token === "</b>") bold.at(-1).push(text.length);
    else if (token !== "<code>" && token !== "</code>") text += ENTITIES[token] ?? token;
  }
  return { text, bold };
}

/** The page's releases in the shape of the fixture. */
const pageReleases = (markdown, en) => page.parseChanges(markdown, en).map(r => ({
  version: r.version,
  date: r.date.join(". "),
  items: r.items.map(it => ({ level: it.level, ...plain(page.inline(it.text)) })),
}));

let checked = 0;
for (const source of [...Object.keys(fixture.samples), "CHANGELOG.md"]) {
  const markdown = fixture.samples[source]?.join("\n") ?? readText(source);
  for (const lang of ["cs", "en"]) {
    const actual = pageReleases(markdown, lang === "en"), expected = fixture[`${source} ${lang}`];
    const versions = list => printable(list.map(r => r.version));
    const sameVersions = versions(actual) === versions(expected);
    if (!sameVersions) failures.push(`${source} ${lang}: releases are ${versions(actual)} on the page, Java has ${versions(expected)}`);
    expected.forEach((release, i) => {
      // with a release missing, compare the others by version, so that one mistake doesn't shift everything
      const match = sameVersions ? actual[i] : actual.find(r => r.version === release.version);
      if (match) compare(`${source} ${lang} [${release.version}]`, match, release, failures, "on the page");
      checked++;
    });
  }
}

if (failures.length) {
  console.error(failures.join("\n"));
  console.error(`\nindex.html reads the changelog differently from the app in ${failures.length} place(s) (${checked} releases checked).`);
  console.error("If you changed CHANGELOG.md, run ./gradlew testDebugUnitTest first and commit app/src/test/fixtures/changelog.json.");
  console.error("Otherwise make parseChanges in index.html follow Changelog.java.");
  process.exit(1);
}
console.log(`index.html reads the changelog like the app: ${checked} releases in Czech and English.`);
