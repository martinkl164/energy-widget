// Tests of the project site: runs the builder (tools/site.mjs) and looks only at the folder it made, the same files
// visitors get.
//
// Usage (from the repo root, with the whole git history):  node --test tools/site.test.mjs
import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import { cpSync, existsSync, mkdirSync, mkdtempSync, readdirSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join, resolve } from "node:path";
import test, { after } from "node:test";
import { pathToFileURL } from "node:url";
import vm from "node:vm";

const REPO = resolve(import.meta.dirname, "..");
const temp = mkdtempSync(join(tmpdir(), "hdo-site-"));
after(() => rmSync(temp, { recursive: true, force: true }));

const build = (out, repo = REPO) => spawnSync(process.execPath, [join(REPO, "tools", "site.mjs"), out, repo], { encoding: "utf8" });
const filesIn = dir => readdirSync(dir, { recursive: true, withFileTypes: true }).filter(e => e.isFile())
  .map(e => join(e.parentPath, e.name).slice(dir.length + 1).replaceAll("\\", "/")).sort();

const site = join(temp, "site");
const built = build(site);
assert.equal(built.status, 0, built.stderr);
const read = path => readFileSync(join(site, path), "utf8");

test("the site holds exactly the listed files and no internal document", () => {
  assert.deepEqual(filesIn(site), [
    "CHANGELOG.md",
    "demo/index.html",
    "demo/widget-sizes.js",
    "docs/img/app-calendar.png",
    "docs/img/looks.png",
    "docs/img/share.png",
    "docs/img/simulator.png",
    "docs/img/state-ending.png",
    "docs/img/state-expired.png",
    "docs/img/state-high.png",
    "docs/img/state-low.png",
    "docs/img/widget-day.gif",
    "en/index.html",
    "index.html",
    "install-guide.html",
    "install-guide.pdf",
    "navod-instalace.html",
    "navod-instalace.pdf",
    "sitemap.xml",
  ]);
});

// ---- the pages ----

const TAG = /<([a-z][a-z0-9]*)((?:[^>"]|"[^"]*")*)>/g;
/** The opening tags of a page, scripts and comments left out: name, attributes and where the content starts. */
const tagsOf = html => [...html.replace(/<!--[\s\S]*?-->|(?<=<script[^>]*>)[\s\S]*?(?=<\/script>)/g, s => " ".repeat(s.length)).matchAll(TAG)]
  .map(m => ({ name: m[1], start: m.index + m[0].length,
    attrs: Object.fromEntries([...m[2].matchAll(/([\w:-]+)(?:="([^"]*)")?/g)].map(a => [a[1], unescape(a[2] ?? "")])) }));
const unescape = text => text.replaceAll("&quot;", '"').replaceAll("&lt;", "<").replaceAll("&amp;", "&");

/** The English texts of the project page as the maintainer wrote them. */
const EN = vm.runInNewContext(`(${/const EN = (\{[\s\S]*?\n {2}\});/.exec(readFileSync(join(REPO, "index.html"), "utf8"))[1]})`);
/** The same text as /en/ has it, one folder deeper: links to another file start with ../ */
const inEn = html => html.replace(/(href=")(?!https?:|mailto:|#)/g, "$1../");

test("the English page has every text in English in its HTML and says it is English", () => {
  const cs = read("index.html"), en = read("en/index.html");
  assert.equal(tagsOf(cs)[0].attrs.lang, "cs");
  assert.equal(tagsOf(en)[0].attrs.lang, "en");
  assert.match(en, /<h1[^>]*>See when cheap electricity is on<\/h1>/);

  const translated = html => tagsOf(html).filter(t => t.attrs["data-t"] || t.attrs["data-ta"]);
  assert.deepEqual(translated(en).map(t => [t.attrs["data-t"], t.attrs["data-ta"]]), translated(cs).map(t => [t.attrs["data-t"], t.attrs["data-ta"]]));
  assert.ok(translated(en).length > 50, "the page has translated elements");
  for (const { name, start, attrs } of translated(en)) {
    const key = attrs["data-t"];
    if (key) {
      const expected = inEn(EN[key]) + `</${name}>`;
      assert.equal(en.slice(start, start + expected.length), expected, key);
    }
    for (const pair of attrs["data-ta"]?.split(" ") ?? []) {
      const [attr, k] = pair.split(":");
      const expected = attr === "href" && !/^https?:/.test(EN[k]) ? "../" + EN[k] : EN[k];
      assert.equal(attrs[attr], expected, `${attr} of ${k}`);
    }
  }
});

test("each project page holds only the texts of its language", () => {
  const cs = read("index.html"), en = read("en/index.html");
  for (const { start, attrs } of tagsOf(cs).filter(t => t.attrs["data-t"])) {
    const key = attrs["data-t"], czech = cs.slice(start, start + 25), english = EN[key].slice(0, 25);
    if (czech.startsWith("<") || english.length < 15) continue; // an empty element, or a word both languages could share
    assert.ok(!en.includes(czech), `${key}: the English page has the Czech text`);
    assert.ok(!cs.includes(english), `${key}: the Czech page has the English text`);
  }
});

const ADDRESS = "https://martinkl164.github.io/energy-widget/";
/** File on the site → its address and the addresses of its language versions. */
const project = { cs: ADDRESS, en: ADDRESS + "en/" };
const guides = { cs: ADDRESS + "navod-instalace.html", en: ADDRESS + "install-guide.html" };
const PAGES = {
  "index.html": { lang: "cs", address: project.cs, versions: project },
  "en/index.html": { lang: "en", address: project.en, versions: project },
  "demo/index.html": { lang: "cs", address: ADDRESS + "demo/", versions: {} },
  "navod-instalace.html": { lang: "cs", address: guides.cs, versions: guides },
  "install-guide.html": { lang: "en", address: guides.en, versions: guides },
};

test("PAGES here and in tools/site.mjs have every page of the site", () => {
  const sitemap = read("sitemap.xml");
  for (const path of filesIn(site).filter(f => f.endsWith(".html"))) {
    assert.ok(PAGES[path], `${path} is missing in PAGES of tools/site.test.mjs`);
    assert.ok(sitemap.includes(`<loc>${PAGES[path].address}</loc>`), `${path} is missing in the sitemap: add it to PAGES in tools/site.mjs`);
  }
});

/** What a page says about itself to search engines and chats. */
function headOf(path) {
  const html = read(path), tags = tagsOf(html), title = tags.find(t => t.name === "title");
  const meta = Object.fromEntries(tags.filter(t => t.name === "meta").map(t => [t.attrs.name ?? t.attrs.property, t.attrs.content]));
  const links = rel => tags.filter(t => t.name === "link" && t.attrs.rel === rel).map(t => t.attrs);
  return { lang: tags[0].attrs.lang, title: unescape(html.slice(title.start, html.indexOf("</title>"))), meta, links };
}

test("every page has its own title and description, a canonical address and a link preview", () => {
  const titles = new Set(), descriptions = new Set();
  for (const [path, { lang, address }] of Object.entries(PAGES)) {
    const { title, meta, links, lang: declared } = headOf(path);
    assert.equal(declared, lang, path);
    assert.match(title, /HDO/, path);
    assert.ok(meta.description?.length > 60, `${path} has a description`);
    titles.add(title); descriptions.add(meta.description);
    assert.deepEqual(links("canonical").map(l => l.href), [address], path);
    assert.deepEqual(
      [meta["og:title"], meta["og:description"], meta["og:url"], meta["og:locale"], meta["og:type"]],
      [title, meta.description, address, { cs: "cs_CZ", en: "en_US" }[lang], "website"], path);
    assert.equal(meta["og:image"], ADDRESS + "docs/img/share.png", path);
    assert.ok(meta["og:image:alt"], path);
    const png = readFileSync(join(site, "docs/img/share.png"));
    assert.deepEqual([meta["og:image:width"], meta["og:image:height"]], [String(png.readUInt32BE(16)), String(png.readUInt32BE(20))], path);
  }
  assert.equal(titles.size, 5);
  assert.equal(descriptions.size, 5);
  assert.equal(headOf("index.html").title, "Widget HDO pro Android: kdy běží nízký tarif ČEZ");
  assert.equal(headOf("en/index.html").title, "HDO widget for Android: when ČEZ's low tariff is on");
});

test("the Czech and English versions link each other and themselves, the simulator is only Czech", () => {
  for (const [path, { versions }] of Object.entries(PAGES)) {
    const alternates = headOf(path).links("alternate").map(l => [l.hreflang, l.href]);
    assert.deepEqual(alternates, Object.entries(versions), path);
  }
});

test("every link, image, script and fetched file of the site exists", () => {
  const files = new Set(filesIn(site)), broken = [];
  const fileOf = address => address.slice(ADDRESS.length).replace(/(^|\/)$/, "$1index.html");
  let checked = 0;
  for (const path of files) {
    if (!path.endsWith(".html")) continue;
    const html = read(path);
    const targets = [...html.matchAll(/fetch\("([^"]+)"/g)].map(m => m[1]);
    for (const { attrs } of tagsOf(html)) {
      targets.push(...[attrs.href, attrs.src, attrs["data-src"]].filter(v => v !== undefined));
      if (attrs.content?.startsWith(ADDRESS)) targets.push(attrs.content); // the link preview
    }
    for (const target of targets) {
      const url = new URL(target, PAGES[path].address), hash = url.hash.slice(1);
      url.hash = url.search = "";
      if (!url.href.startsWith(ADDRESS)) { // another site; a link out of the project by mistake is broken too
        if (url.origin === new URL(ADDRESS).origin) broken.push(`${path}: ${target}`);
        continue;
      }
      checked++;
      const file = fileOf(url.href);
      if (!files.has(file) || (hash && !tagsOf(read(file)).some(t => t.attrs.id === hash))) broken.push(`${path}: ${target}`);
    }
  }
  assert.deepEqual(broken, []);
  assert.ok(checked > 40, `only ${checked} links found`);
});

test("both project pages keep the disclaimer and the step to turn the protection back on", () => {
  for (const [path, texts] of Object.entries({
    "index.html": ["„tak, jak je“, bez záruky", "na vlastní riziko", "hned potom obojí zase zapněte", "Automatické blokování", "neznámého zdroje"],
    "en/index.html": ["as is, without warranty", "at your own risk", "turn both back on right after", "Auto Blocker", "Install unknown apps"],
  })) for (const text of texts) assert.ok(read(path).includes(text), `${path}: ${text}`);
});

// ---- the builder in a small repository of its own ----

/** A repository with everything the site needs; the files named in `dates` have their last commit on that day. */
function repoWith({ name, dates = {}, edit = {}, without = [] }) {
  const repo = join(temp, name);
  for (const path of ["index.html", "navod-instalace.html", "navod-instalace.pdf", "install-guide.html", "install-guide.pdf",
    "CHANGELOG.md", "demo", "docs/img"]) cpSync(join(REPO, path), join(repo, path), { recursive: true });
  for (const [path, change] of Object.entries(edit)) {
    const before = readFileSync(join(repo, path), "utf8"), changed = change(before);
    assert.notEqual(changed, before, `the test changed ${path}`);
    writeFileSync(join(repo, path), changed);
  }
  for (const path of without) rmSync(join(repo, path));
  const git = (args, date = "2026-01-01") => {
    const r = spawnSync("git", ["-C", repo, "-c", "user.name=test", "-c", "user.email=test@example.com", "-c", "commit.gpgsign=false", ...args],
      { encoding: "utf8", env: { ...process.env, GIT_AUTHOR_DATE: `${date}T12:00:00Z`, GIT_COMMITTER_DATE: `${date}T12:00:00Z` } });
    assert.equal(r.status, 0, r.stderr);
  };
  git(["init", "--quiet"]);
  git(["add", "--all"]);
  git(["commit", "--quiet", "-m", "all"]);
  for (const [path, date] of Object.entries(dates)) {
    writeFileSync(join(repo, path), readFileSync(join(repo, path), "utf8") + "\n");
    git(["commit", "--quiet", "-m", path, "--", path], date);
  }
  return repo;
}

test("the sitemap lists the five pages with the day their source last changed", () => {
  const repo = repoWith({ name: "dates", dates: { "index.html": "2026-03-04", "demo/index.html": "2026-05-06",
    "navod-instalace.html": "2026-07-08", "CHANGELOG.md": "2026-09-10" } });
  const out = join(temp, "dates-site");
  assert.equal(build(out, repo).status, 0);
  const sitemap = readFileSync(join(out, "sitemap.xml"), "utf8");
  assert.match(sitemap, /^<\?xml version="1.0" encoding="UTF-8"\?>\n<urlset xmlns="http:\/\/www.sitemaps.org\/schemas\/sitemap\/0.9">/);
  assert.deepEqual([...sitemap.matchAll(/<url><loc>(.*?)<\/loc><lastmod>(.*?)<\/lastmod><\/url>/g)].map(m => [m[1], m[2]]), [
    [ADDRESS, "2026-03-04"],
    [ADDRESS + "en/", "2026-03-04"],
    [ADDRESS + "demo/", "2026-05-06"],
    [ADDRESS + "navod-instalace.html", "2026-07-08"],
    [ADDRESS + "install-guide.html", "2026-01-01"],
  ]);
});

/** The build of a repository with this problem stops, names it and publishes nothing. */
function stops(given, ...reasons) {
  const out = join(temp, given.name + "-site"), r = build(out, repoWith(given));
  assert.equal(r.status, 1, r.stderr || "it was built");
  for (const reason of reasons) assert.match(r.stderr, reason);
  assert.ok(!r.stderr.includes("    at "), "a reason for people, not a stack trace");
  assert.ok(!existsSync(out), "nothing was written");
}

test("a missing English text stops the build and is named", () => {
  stops({ name: "no-text", edit: { "index.html": html => html.replace(/^ *howH: .*\n/m, "") } }, /"howH"/);
  stops({ name: "no-attribute", edit: { "index.html": html => html.replace(/^ *aLow: .*\n/m, "") } }, /"aLow"/);
  stops({ name: "no-script-text", edit: { "index.html": html => html.replace(/, chFail: "The .*?"/, "") } }, /"chFail"/);
});

test("a text that is neither translated nor marked as the same in both languages stops the build and is named", () => {
  const broken = (name, from, to, ...reasons) =>
    stops({ name, edit: { "index.html": html => html.replace(from, () => to) } }, ...reasons);
  const at = '<section id="faq">'; // the new things go in front of it
  broken("new-text", at, `<p>Nový odstavec s <b>důrazem</b></p>${at}`, /"Nový odstavec s"/, /"důrazem"/);
  broken("text-around", '<div class="faq">', '<div class="faq">Holý text', /"Holý text"/);
  broken("new-alt", at, `<img src="docs/img/looks.png" alt="Tři vzhledy">${at}`, /alt="Tři vzhledy"/);
  broken("new-title", at, `<i title='Nápověda'></i>${at}`, /title='Nápověda'/);
  broken("lost-attribute", ' data-ta="aria-label:phoneLabel"', "", /aria-label="Animovaná plocha telefonu s widgetem"/);
  broken("lost-mark", /(<div class="w low" id="w") translate="no"/, '<div class="w low" id="w"', /"NÍZKÝ TARIF"/, /"do 14:30"/);
});

test("a marked text, a text without letters and a comment need no translation", () => {
  const out = join(temp, "marked-site"), added = `<!-- poznámka --><p translate="no">ČEZ <b>Distribuce</b></p><img src="docs/img/looks.png" alt="ČEZ" translate="no"><i>&nbsp;14:30 ▾</i>`;
  const r = build(out, repoWith({ name: "marked", edit: { "index.html": html => html.replace('<section id="faq">', all => added + all) } }));
  assert.equal(r.status, 0, r.stderr);
  assert.ok(readFileSync(join(out, "en/index.html"), "utf8").includes("ČEZ <b>Distribuce</b>"));
});

test("an English text left over after its element is gone stops the build and is named", () => {
  stops({ name: "left-over", edit: { "index.html": html => html.replace(/^ *<li data-t="app3">.*\n/m, "").replace(/ data-t="simH"/, "") } }, /"app3"/, /"simH"/);
});

test("a missing file of the list stops the build and is named", () => {
  stops({ name: "no-file", without: ["install-guide.pdf", "docs/img/share.png"] }, /install-guide\.pdf/, /docs\/img\/share\.png/);
});

test("without the git history there is no true date for the sitemap, so the build stops", () => {
  const shallow = join(temp, "shallow"), out = join(temp, "shallow-site");
  const full = repoWith({ name: "full", dates: { "index.html": "2026-03-04", "demo/index.html": "2026-05-06" } });
  assert.equal(spawnSync("git", ["clone", "--quiet", "--depth", "1", pathToFileURL(full).href, shallow]).status, 0);
  const r = build(out, shallow);
  assert.equal(r.status, 1);
  assert.match(r.stderr, /history/);
  assert.ok(!existsSync(out));
});

test("a new build leaves nothing of the last one, and a folder that is not a site is left alone", () => {
  const out = join(temp, "again");
  assert.equal(build(out).status, 0);
  writeFileSync(join(out, "old.html"), "old");
  assert.equal(build(out).status, 0);
  assert.deepEqual(filesIn(out), filesIn(site));

  const other = join(temp, "other");
  mkdirSync(other);
  writeFileSync(join(other, "notes.txt"), "keep");
  assert.equal(build(other).status, 1);
  assert.deepEqual(filesIn(other), ["notes.txt"]);
});
