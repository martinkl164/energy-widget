// Checks that the simulator (demo/index.html) computes what the Java computes.
//
// The unit tests write golden fixtures to app/src/test/fixtures: the input of every widget scenario
// (schedule, "now", look, form) with every model field the widget shows, the form for each widget size,
// the hours texts and the calendar model of the app screen. This script runs the demo's model block
// (between "#region model" and "#endregion model" in its script) in Node and compares every field,
// naming the scenario and the field.
//
// The project page (index.html) plays a small Barevný widget of its own: its texts (the "#region widget" block)
// are compared with the demo's model for every minute of the sample day.
//
// Usage (from the repo root, after ./gradlew testDebugUnitTest):  node tools/check_demo.mjs [repo dir, default .]
import { compare, loadRegion, printable, readFixture } from "./golden.mjs";

// The app always uses Czech time, the demo the browser's: run it in the Czech zone wherever this runs.
process.env.TZ = "Europe/Prague";

/** Model fields are strings, numbers, booleans and enums; anything structured compares by its JSON. */
const same = (a, b) => a === b || typeof a === "object" && typeof b === "object" && JSON.stringify(a) === JSON.stringify(b);

/** "2026-12-20T10:05:30" as local time, like Java's LocalDateTime. */
function localDateTime(s) {
  const [, y, mo, d, h, mi, sec] = s.match(/^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})$/).map(Number);
  return new Date(y, mo - 1, d, h, mi, sec);
}

/** Java enum names → the demo's keys: CLASSIC → "classic", MEDIUM_TALL → { width: "medium", height: "tall" }. */
const lookKey = look => look.toLowerCase();
const formOf = name => { const [width, height] = name.toLowerCase().split("_"); return { width, height }; };
const formName = f => (f.width + "_" + f.height).toUpperCase();
/** The demo's model values in Java's terms: the tone is a key there ("low"), an enum here (LOW). */
const fromDemo = { tone: t => t?.toUpperCase() };

// the page loads demo/widget-sizes.js (the one size table, which Gradle turns into Java too) before its script
const demo = loadRegion("demo/index.html", "model", ["Schedule", "form", "tariffStatus", "widgetModel", "hoursText", "calendarModel"], ["demo/widget-sizes.js"]);
const widget = readFixture("widget-model.json"), format = readFixture("hdo-format.json"), calendar = readFixture("calendar-model.json");
const failures = [];

for (const c of widget.forms) {
  const actual = formName(demo.form(lookKey(c.look), c.widthDp, c.heightDp, c.fontScale));
  if (actual !== c.form) {
    failures.push(`form ${c.look} ${c.widthDp}×${c.heightDp} dp, font ${c.fontScale}: demo gives ${actual}, Java ${c.form}`);
  }
}

for (const c of widget.scenarios) {
  const name = `${c.look} ${c.form} ${c.schedule ?? "(no data)"} ${c.now}`;
  const schedule = c.schedule == null ? null : new demo.Schedule(new Map(Object.entries(widget.schedules[c.schedule])));
  let m;
  try {
    const now = localDateTime(c.now);
    m = demo.widgetModel(lookKey(c.look), formOf(c.form), schedule, demo.tariffStatus(schedule, now), now);
  } catch (e) {
    failures.push(`${name}: the demo throws ${e.stack}`);
    continue;
  }
  for (const [field, fallback] of Object.entries(widget.fields)) {
    // a field the model leaves out has its type's default: null, false or 0
    const expected = c.model[field] ?? fallback;
    const raw = fromDemo[field] ? fromDemo[field](m[field]) : m[field];
    const actual = raw ?? fallback;
    if (!same(actual, expected)) failures.push(`${name}: ${field} is ${printable(raw)} in the demo, Java has ${printable(expected)}`);
  }
}

for (const c of format.hours) {
  const actual = demo.hoursText(c.minutes);
  if (actual !== c.text) failures.push(`hours ${c.minutes} min: demo gives ${printable(actual)}, Java ${printable(c.text)}`);
}

for (const c of calendar.scenarios) {
  const name = `calendar ${c.schedule ?? "(no data)"} ${c.now}` + (c.downloadedOn ? ` downloaded ${c.downloadedOn}` : "")
    + (c.changed?.length ? ` changed ${c.changed.join(",")}` : "");
  const schedule = c.schedule == null ? null : new demo.Schedule(new Map(Object.entries(calendar.schedules[c.schedule])));
  let m;
  try {
    m = demo.calendarModel(schedule, localDateTime(c.now), c.downloadedOn ?? null, c.changed ?? []);
  } catch (e) {
    failures.push(`${name}: the demo throws ${e.stack}`);
    continue;
  }
  compare(name, m, c.model, failures, "in the demo");
}

const checked = `${widget.scenarios.length} widget scenarios, ${calendar.scenarios.length} calendar scenarios, ${widget.forms.length} forms, ${format.hours.length} hours texts`;
if (failures.length) {
  console.error(failures.join("\n"));
  console.error(`\ndemo/index.html differs from the Java in ${failures.length} place(s) (${checked}).`);
  console.error("Port the Java change to the demo, or if the Java is wrong, fix it and rerun the unit tests.");
  process.exit(1);
}
console.log(`demo/index.html matches the Java: ${checked}.`);

const differences = projectPageDifferences();
if (differences.length) {
  console.error(differences.join("\n"));
  console.error("\nThe widget on the project page (index.html, #region widget) differs from the demo.");
  process.exit(1);
}
console.log("index.html shows the widget's texts like the demo.");

/** Every minute of the page's sample day, with the same times tomorrow: each different text with the first minute it shows. */
function projectPageDifferences() {
  const page = loadRegion("index.html", "widget", ["NT", "hm", "widgetTexts"]);
  const times = page.NT.map(([a, b]) => page.hm(a) + "-" + page.hm(b)).join("; ");
  const schedule = new demo.Schedule(new Map(["2026-12-18", "2026-12-19", "2026-12-20"].map(day => [day, times])));
  const differences = new Map();
  for (let minute = 0; minute < 24 * 60; minute++) {
    const now = new Date(2026, 11, 18, 0, minute);
    const m = demo.widgetModel("classic", { width: "medium", height: "compact" }, schedule, demo.tariffStatus(schedule, now), now);
    const texts = page.widgetTexts(minute);
    for (const field of ["title", "headline", "list"]) {
      const expected = m[field].replaceAll("\u2060", ""); // the word joiners only steer the phone's line breaks
      const difference = `${field} is ${printable(texts[field])}, the widget says ${printable(expected)}`;
      if (texts[field] !== expected && !differences.has(difference)) differences.set(difference, page.hm(minute));
    }
  }
  return [...differences].map(([difference, from]) => `index.html from ${from}: ${difference}`);
}
