// Checks that the simulator (demo/index.html) computes what the Java computes.
//
// The unit tests write golden fixtures to app/src/test/fixtures: the input of every widget scenario
// (schedule, "now", look, form) with every model field the widget shows, the form for each widget size,
// the hours texts and the calendar model of the app screen. This script runs the demo's model block
// (between "#region model" and "#endregion model" in its script) in Node and compares every field,
// naming the scenario and the field.
//
// Usage (from the repo root, after ./gradlew testDebugUnitTest):  node tools/check_demo.mjs [repo dir, default .]
import { existsSync, readFileSync } from "node:fs";
import { join, resolve } from "node:path";
import vm from "node:vm";

// The demo uses local time like the phone; the fixtures have no DST change, but keep it the same everywhere.
process.env.TZ = "Europe/Prague";

const repo = resolve(process.argv[2] ?? ".");
const fixtures = join(repo, "app", "src", "test", "fixtures");

function readFixture(name) {
  const file = join(fixtures, name);
  if (!existsSync(file)) {
    console.error(`${file} is missing: run ./gradlew testDebugUnitTest first.`);
    process.exit(2);
  }
  return JSON.parse(readFileSync(file, "utf8"));
}

/** The demo's model block, run in a context of its own: only plain JavaScript, no page. */
function loadModel() {
  const html = readFileSync(join(repo, "demo", "index.html"), "utf8");
  const start = html.indexOf("/* #region model"), end = html.indexOf("/* #endregion model */");
  if (start < 0 || end < start) {
    console.error('demo/index.html has no "/* #region model" … "/* #endregion model */" block in its script.');
    process.exit(2);
  }
  const lineOffset = html.slice(0, start).split("\n").length - 1;
  const context = vm.createContext({});
  // the page loads demo/widget-sizes.js (the one size table, which Gradle turns into Java too) before its script
  const sizesFile = join(repo, "demo", "widget-sizes.js");
  vm.runInContext(readFileSync(sizesFile, "utf8"), context, { filename: "demo/widget-sizes.js" });
  vm.runInContext(html.slice(start, end), context, { filename: "demo/index.html", lineOffset });
  return vm.runInContext("({ Schedule, form, tariffStatus, widgetModel, hoursText, calendarModel })", context);
}

/** Like the fixtures: invisible characters as \uXXXX, so a missing no-break space shows. */
const printable = v => v === undefined ? "nothing" : JSON.stringify(v).replace(/[\u00a0\u2060]/g, c => "\\u" + c.charCodeAt(0).toString(16).padStart(4, "0"));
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

/** Deep comparison of the calendar model: names the path of every differing field, e.g. days[1].chips[0].state. */
function compare(path, actual, expected, out) {
  if (expected !== null && typeof expected === "object") {
    if (actual === null || typeof actual !== "object") { out.push(`${path} is ${printable(actual)} in the demo, Java has ${printable(expected)}`); return; }
    const keys = Array.isArray(expected) ? expected.keys() : Object.keys(expected);
    for (const k of keys) compare(`${path}${Array.isArray(expected) ? `[${k}]` : "." + k}`, actual[k], expected[k], out);
    if (Array.isArray(expected) && actual.length !== expected.length) out.push(`${path} has ${actual.length} items in the demo, Java has ${expected.length}`);
    if (!Array.isArray(expected)) for (const k of Object.keys(actual)) if (!(k in expected)) out.push(`${path}.${k} is only in the demo`);
  } else if (actual !== expected) out.push(`${path} is ${printable(actual)} in the demo, Java has ${printable(expected)}`);
}

const demo = loadModel();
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
  compare(name, m, c.model, failures);
}

const checked = `${widget.scenarios.length} widget scenarios, ${calendar.scenarios.length} calendar scenarios, ${widget.forms.length} forms, ${format.hours.length} hours texts`;
if (failures.length) {
  console.error(failures.join("\n"));
  console.error(`\ndemo/index.html differs from the Java in ${failures.length} place(s) (${checked}).`);
  console.error("Port the Java change to the demo, or if the Java is wrong, fix it and rerun the unit tests.");
  process.exit(1);
}
console.log(`demo/index.html matches the Java: ${checked}.`);
