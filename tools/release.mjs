// The rules of a release: which version comes next and what the changelog and the release notes say.
// The Release workflow runs it, then tests, builds, saves the changelog to main and publishes.
//
// Usage (from the repo root):  STEP=middle LAST_VERSION=1.6.0 node tools/release.mjs
// Fills in the heading in CHANGELOG.md, writes release-notes.md and prints the version, or says why not and fails.
import { readFileSync, writeFileSync } from "node:fs";
import { pathToFileURL } from "node:url";
import { loadRegion } from "./golden.mjs";

const UNRELEASED = "## Další verze (nevydáno)"; // Changelog.UNRELEASED in the app
const STEPS = ["first", "middle", "last"];

// The page's reader takes the same bullets as the app (check_changelog.mjs), so what counts here is what people will see.
const { parseChanges } = loadRegion("index.html", "changelog", ["parseChanges"]);

/** The current day in Czechia as YYYY-MM-DD. */
export const czechDay = now => new Intl.DateTimeFormat("sv-SE", { timeZone: "Europe/Prague" }).format(now);

/** "1.6.0" → [1, 6, 0]; null for anything else. */
const parts = version => /^\d{1,2}\.\d{1,2}\.\d{1,2}$/.test(version) ? version.split(".").map(Number) : null;
const isHigher = (a, b) => { const i = a.findIndex((n, k) => n !== b[k]); return i >= 0 && a[i] > b[i]; };

/** Sections "## …": the heading without spaces at the end and the text up to the next one. */
function sections(changelog) {
  return [...changelog.matchAll(/^(## .*)$\r?\n?/gm)].map((m, i, all) => ({
    heading: m[1].trimEnd(), body: changelog.slice(m.index + m[0].length, all[i + 1]?.index),
  }));
}

/** How many bullets the app shows for a section, in Czech and in English. */
const bullets = section => [false, true].map(en => parseChanges("## 0.0 – 2026-01-01\n" + section.body, en)[0]?.items.length ?? 0);

/**
 * lastVersion: the highest released version, "" before the first release; step: "first" | "middle" | "last" number goes up;
 * date: YYYY-MM-DD. Returns { version, changelog, notes }, or { stop: reason }.
 */
export function prepareRelease({ changelog, lastVersion, step, date }) {
  const last = parts(lastVersion || "0.0.0"), raised = STEPS.indexOf(step);
  if (!last) return { stop: `The last version "${lastVersion}" is not X.Y.Z with each part 0-99.` };
  if (raised < 0) return { stop: `Unknown step "${step}": choose ${STEPS.join(", ")}.` };

  const all = sections(changelog), unreleased = all.filter(s => s.heading === UNRELEASED);
  if (unreleased.length > 1) return { stop: `CHANGELOG.md has more than one section "${UNRELEASED}": merge them.` };

  // a version without a tag: the last run saved the changelog, but didn't publish
  const pending = all.find(s => { const v = parts(s.heading.split(" ")[1]); return v && isHigher(v, last); });
  if (pending && unreleased.some(s => bullets(s).some(n => n > 0))) {
    return { stop: `"${pending.heading}" is in CHANGELOG.md, but not released yet. Move the bullets from "${UNRELEASED}" to "${pending.heading}", then run again.` };
  }
  const section = pending ?? unreleased[0];
  if (!section) return { stop: `CHANGELOG.md has no section "${UNRELEASED}", so there is nothing to release.` };
  const [czech, english] = bullets(section);
  if (!czech && !english) return { stop: `"${section.heading}" in CHANGELOG.md has no bullets under "**Co je nového**" and "**What's new**", so there is nothing to release.` };
  if (czech !== english) return { stop: `"${section.heading}" in CHANGELOG.md has ${czech} Czech and ${english} English bullets: every change needs both.` };
  if (pending) return { version: pending.heading.split(" ")[1], changelog, notes: section.body };

  if (last[raised] === 99) {
    return { stop: `The ${step} number of ${lastVersion} is already 99. ` + (raised ? `Choose the "${STEPS[raised - 1]}" number.` : "There is no higher version.") };
  }
  const version = last.map((n, i) => i < raised ? n : i === raised ? n + 1 : 0).join(".");
  const heading = new RegExp("^" + UNRELEASED.replace(/[()]/g, "\\$&") + "(?=\\s*$)", "m");
  return { version, changelog: changelog.replace(heading, `## ${version} – ${date}`), notes: section.body };
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const r = prepareRelease({ changelog: readFileSync("CHANGELOG.md", "utf8"), lastVersion: process.env.LAST_VERSION ?? "",
                             step: process.env.STEP ?? "middle", date: czechDay(new Date()) });
  if (r.stop) {
    console.error(r.stop);
    process.exit(1);
  }
  writeFileSync("CHANGELOG.md", r.changelog);
  writeFileSync("release-notes.md", r.notes);
  console.log(r.version);
}
