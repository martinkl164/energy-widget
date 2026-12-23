// Shared by check_demo.mjs and check_changelog.mjs: reads the golden fixtures the unit tests write to
// app/src/test/fixtures, runs a "#region" block of a page in Node and compares its results with the Java's.
// release.mjs uses it to count bullets with the page's changelog reader.
import { existsSync, readFileSync } from "node:fs";
import { join, resolve } from "node:path";
import vm from "node:vm";

const repo = resolve(process.argv[2] ?? ".");

/** A text file of the repo, path from its root. */
export const readText = path => readFileSync(join(repo, path), "utf8");

export function readFixture(name) {
  const file = join(repo, "app", "src", "test", "fixtures", name);
  if (!existsSync(file)) {
    console.error(`${file} is missing: run ./gradlew testDebugUnitTest first.`);
    process.exit(2);
  }
  return JSON.parse(readFileSync(file, "utf8"));
}

/**
 * Runs the page's block between "#region <name>" and "#endregion <name>" in a context of its own (only plain
 * JavaScript, no page), after the given scripts, and returns the named functions.
 */
export function loadRegion(page, name, functions, scripts = []) {
  const html = readText(page);
  const start = html.indexOf(`/* #region ${name}`), end = html.indexOf(`/* #endregion ${name} */`);
  if (start < 0 || end < start) {
    console.error(`${page} has no "/* #region ${name}" … "/* #endregion ${name} */" block in its script.`);
    process.exit(2);
  }
  const lineOffset = html.slice(0, start).split("\n").length - 1;
  const context = vm.createContext({});
  for (const script of scripts) vm.runInContext(readText(script), context, { filename: script });
  vm.runInContext(html.slice(start, end), context, { filename: page, lineOffset });
  return vm.runInContext(`({ ${functions.join(", ")} })`, context);
}

/** Like the fixtures: invisible characters as \uXXXX, so a missing no-break space shows. */
export const printable = v => v === undefined ? "nothing" : JSON.stringify(v).replace(/[\u00a0\u2060]/g, c => "\\u" + c.charCodeAt(0).toString(16).padStart(4, "0"));

/** Deep comparison: names the path of every differing field, e.g. days[1].chips[0].state. `where`: "in the demo". */
export function compare(path, actual, expected, out, where) {
  if (expected !== null && typeof expected === "object") {
    if (actual === null || typeof actual !== "object") { out.push(`${path} is ${printable(actual)} ${where}, Java has ${printable(expected)}`); return; }
    const keys = Array.isArray(expected) ? expected.keys() : Object.keys(expected);
    for (const k of keys) compare(`${path}${Array.isArray(expected) ? `[${k}]` : "." + k}`, actual[k], expected[k], out, where);
    if (Array.isArray(expected) && actual.length !== expected.length) out.push(`${path} has ${actual.length} items ${where}, Java has ${expected.length}`);
    if (!Array.isArray(expected)) for (const k of Object.keys(actual)) if (!(k in expected)) out.push(`${path}.${k} is only ${where}`);
  } else if (actual !== expected) out.push(`${path} is ${printable(actual)} ${where}, Java has ${printable(expected)}`);
}
