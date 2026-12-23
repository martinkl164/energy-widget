// Builds the whole project site for GitHub Pages: copies the listed files and makes the English project page and the
// sitemap. The Pages workflow publishes the folder, tools/site.test.mjs checks it.
//
// Usage (from the repo root):  node tools/site.mjs [output dir, default build/site] [repo dir, default .]
// When something is missing, it says what and leaves the output as it was.
// Preview: python -m http.server -d build/site
import { execFileSync } from "node:child_process";
import { existsSync, mkdirSync, readdirSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import vm from "node:vm";

const ADDRESS = "https://martinkl164.github.io/energy-widget/";

/** Everything copied to the site, by name: a new file in the repo is not published until it is listed here. */
const FILES = [
  "index.html", "demo/index.html", "demo/widget-sizes.js",
  "navod-instalace.html", "navod-instalace.pdf", "install-guide.html", "install-guide.pdf",
  "CHANGELOG.md", // the project page reads it at run time
  ...["app-calendar.png", "looks.png", "share.png", "simulator.png", "state-ending.png", "state-expired.png",
    "state-high.png", "state-low.png", "widget-day.gif"].map(name => "docs/img/" + name),
];

/** Address on the site → the file that the page is made from. */
const PAGES = {
  "": "index.html", "en/": "index.html", "demo/": "demo/index.html",
  "navod-instalace.html": "navod-instalace.html", "install-guide.html": "install-guide.html",
};

/** Stops the build; each problem is one line for the maintainer. */
class Problems extends Error {
  constructor(...lines) { super(lines.join("\n")); }
}

const attribute = text => text.replaceAll("&", "&amp;").replaceAll('"', "&quot;").replaceAll("<", "&lt;");

/** Where the content of an element ends: its closing tag, past any elements of the same name inside. */
function contentEnd(html, start, name) {
  const tags = new RegExp(`<(/?)${name}\\b(?:[^>"]|"[^"]*")*>`, "gi");
  tags.lastIndex = start;
  for (let depth = 1, m; (m = tags.exec(html));) if ((depth += m[1] ? -1 : 1) === 0) return m.index;
  throw new Problems(`index.html: <${name}> has no closing tag`);
}

const VOID = /^(?:area|base|br|col|embed|hr|img|input|link|meta|source|track|wbr)$/i; // these have no content
const READABLE = ["alt", "aria-label", "title", "placeholder"]; // attributes that people read or hear
const hasLetters = text => /\p{L}/u.test(text.replace(/&#?\w+;/g, "")); // digits and symbols need no translation

/**
 * Puts texts into the elements with data-t="key" and data-ta="attribute:key". Tells which keys it needed and which texts
 * would stay Czech: an element whose texts are the same in both languages says so with translate="no".
 */
function fill(html, texts) {
  const TAG = /<!--[\s\S]*?-->|<[!\/][^>]*>|<(script|style)\b[\s\S]*?<\/\1>|<([a-z][a-z0-9]*)(?:[^>"]|"[^"]*")*>/gi;
  const keys = new Set(), problems = [];
  let filled = "", copied = 0, textStart = 0, sameUntil = 0;
  const checkText = end => {
    const text = html.slice(textStart, end).replace(/\s+/g, " ").trim();
    if (textStart >= sameUntil && hasLetters(text)) {
      problems.push(`index.html: the text "${text}" is not translated: give its element data-t="key", or translate="no" if it is the same in both languages`);
    }
  };
  for (let m; (m = TAG.exec(html));) {
    const name = m[2], value = attr => m[0].match(new RegExp(`\\s${attr}="([^"]*)"`))?.[1];
    checkText(m.index);
    textStart = TAG.lastIndex;
    if (!name) continue; // a comment, closing tag, script or style
    const same = value("translate") === "no";
    if (same && !VOID.test(name)) sameUntil = Math.max(sameUntil, contentEnd(html, textStart, name));
    let tag = m[0];
    for (const attr of same || m.index < sameUntil ? [] : READABLE) {
      const [found, text] = m[0].match(new RegExp(`\\s${attr}\\s*=\\s*("[^"]*"|'[^']*'|[^\\s>]+)`, "i")) ?? [];
      if (found && hasLetters(text) && !new RegExp(`\\sdata-ta="(?:[^"]* )?${attr}:`).test(m[0])) {
        problems.push(`index.html: ${found.trim()} of <${name}> is not translated: add data-ta="${attr}:key", or translate="no" if it is the same in both languages`);
      }
    }
    for (const pair of value("data-ta")?.split(" ") ?? []) {
      const [attr, key] = pair.split(":");
      if (value(attr) === undefined) problems.push(`index.html: <${name} data-ta="${pair}"> has no attribute ${attr}`);
      keys.add(key);
      tag = tag.replace(new RegExp(`(\\s${attr}=")[^"]*`), (_, start) => start + attribute(texts[key] ?? ""));
    }
    filled += html.slice(copied, m.index) + tag;
    copied = TAG.lastIndex;
    const key = value("data-t");
    if (key) {
      keys.add(key);
      filled += texts[key] ?? "";
      copied = textStart = TAG.lastIndex = contentEnd(html, copied, name);
    }
  }
  checkText(html.length);
  return { html: filled + html.slice(copied), keys, problems };
}

/** The Czech and the English project page from index.html. */
function projectPages(source) {
  const region = source.match(/\/\* #region texts[\s\S]*?\/\* #endregion texts \*\//)?.[0];
  if (!region) throw new Problems('index.html has no "/* #region texts" … "/* #endregion texts */" block in its script');
  const { EN, CS } = vm.runInNewContext(region + "\n({ EN, CS })", {}, { filename: "index.html, #region texts" });

  const { html: english, keys, problems } = fill(source, EN);
  for (const key of Object.keys(CS)) keys.add(key);
  const missing = [...keys].filter(key => !EN[key]), unused = Object.keys(EN).filter(key => !keys.has(key));
  if (problems.length || missing.length || unused.length) {
    throw new Problems(...problems, ...missing.map(key => `index.html: "${key}" has no English text in EN`),
      ...unused.map(key => `index.html: the English text "${key}" in EN is not used by any element or by CS`));
  }

  // each page gets only its own texts, not the dictionary
  const withTexts = (html, texts) => html.replace(region,
    () => `const TEXTS = ${JSON.stringify(Object.fromEntries(Object.keys(CS).map(key => [key, texts[key]])))};`);
  // /en/ is one folder deeper; addresses with a scheme, from the root and within the page stay
  const deeper = html => html.replace(/<script\b[\s\S]*?<\/script>|(\s(?:href|src|data-src)=")(?![a-z][a-z0-9+.-]*:|[/#])(?:\.\/)?/gi,
    (all, start) => start ? start + "../" : all);
  return { "index.html": withTexts(source, CS), "en/index.html": deeper(withTexts(english, EN)) };
}

/** The day of the last commit that changed a file, YYYY-MM-DD. */
function lastChanged(repo, file) {
  const day = git(repo, "log", "-1", "--format=%cs", "--", file);
  if (!day) throw new Problems(`${file} is not in the git history: commit it, the sitemap needs the day of its last change`);
  return day;
}

function git(repo, ...args) {
  try {
    return execFileSync("git", ["-C", repo, ...args], { encoding: "utf8", stdio: ["ignore", "pipe", "pipe"] }).trim();
  } catch (e) {
    throw new Problems(`git can't read the history of ${repo}: ${(e.stderr || e.message).trim()}`);
  }
}

function sitemap(repo) {
  // in a shallow clone every file seems to have changed in the oldest commit it has
  if (git(repo, "rev-parse", "--is-shallow-repository") !== "false") {
    throw new Problems("The sitemap needs the whole git history, this clone has only a part of it: git fetch --unshallow, or fetch-depth: 0 in actions/checkout");
  }
  const urls = Object.entries(PAGES).map(([address, source]) =>
    `  <url><loc>${ADDRESS}${address}</loc><lastmod>${lastChanged(repo, source)}</lastmod></url>\n`);
  return `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n${urls.join("")}</urlset>\n`;
}

/** The whole site: path → content. */
function buildSite(repo) {
  const missing = FILES.filter(file => !existsSync(join(repo, file)));
  if (missing.length) throw new Problems(...missing.map(file => `${file} is on the site's list (FILES in tools/site.mjs), but missing`));
  const files = Object.fromEntries(FILES.map(file => [file, readFileSync(join(repo, file))]));
  return { ...files, ...projectPages(files["index.html"].toString()), "sitemap.xml": sitemap(repo) };
}

/** Replaces the last site in the folder. Any other folder with something in it stays: it could be a mistyped path. */
function write(site, out) {
  if (existsSync(out) && readdirSync(out).length && !existsSync(join(out, "sitemap.xml"))) {
    throw new Problems(`${out} is not empty and doesn't hold a built site: choose another folder or delete it`);
  }
  rmSync(out, { recursive: true, force: true });
  for (const [path, content] of Object.entries(site)) {
    mkdirSync(dirname(join(out, path)), { recursive: true });
    writeFileSync(join(out, path), content);
  }
}

const out = resolve(process.argv[2] ?? "build/site"), repo = resolve(process.argv[3] ?? ".");
try {
  const site = buildSite(repo);
  write(site, out);
  console.log(`${Object.keys(site).length} files in ${out}`);
} catch (e) {
  if (!(e instanceof Problems)) throw e;
  console.error(e.message);
  process.exit(1);
}
