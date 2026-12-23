// Tests of the release rules (tools/release.mjs): a changelog and the last version in, the release or a reason to stop out.
//
// Usage (from the repo root):  node --test tools/release.test.mjs
import assert from "node:assert/strict";
import test from "node:test";
import { czechDay, prepareRelease } from "./release.mjs";

const INTRO = "# Changelog\n\nChanges go under `## Další verze (nevydáno)`.\n- a bullet in the intro\n\n";
const UNRELEASED = "## Další verze (nevydáno)\n\n**Co je nového**\n- první\n  - vnořená\n- druhá\n\nInstalace: otevřete soubor.\n\n"
  + "**What's new**\n- first\n  - nested\n- second\n\n";
const RELEASED = "## 1.6.0 – 2026-12-21\n\n**Co je nového**\n- staré\n\n**What's new**\n- old\n\n## 1.0 – 2026-12-18\n\nThe first build.\n";
const CHANGELOG = INTRO + UNRELEASED + RELEASED;

const prepare = given => prepareRelease({ changelog: CHANGELOG, lastVersion: "1.6.0", step: "middle", date: "2026-12-30", ...given });
const stops = (given, reason) => {
  const r = prepare(given);
  assert.match(r.stop ?? `no stop: ${r.version}`, reason);
  assert.deepEqual(Object.keys(r), ["stop"], "a stop carries nothing to publish");
};

test("the step says which number goes up and the ones after it start from 0", () => {
  assert.equal(prepare({ lastVersion: "1.5.3", changelog: INTRO + UNRELEASED }).version, "1.6.0");
  assert.equal(prepare({ lastVersion: "1.6.3", step: "last" }).version, "1.6.4");
  assert.equal(prepare({ lastVersion: "1.6.3", step: "first" }).version, "2.0.0");
  assert.equal(prepare({ lastVersion: "1.9.0" }).version, "1.10.0");
});

test("the first release ever starts from 0.0.0", () => {
  assert.equal(prepare({ lastVersion: "", changelog: INTRO + UNRELEASED }).version, "0.1.0");
});

test("a number at 99 stops and says which step to choose", () => {
  stops({ lastVersion: "1.6.99", step: "last" }, /99.*"middle"/);
  stops({ lastVersion: "1.99.0" }, /99.*"first"/);
  stops({ lastVersion: "99.0.0", step: "first" }, /99/);
  assert.equal(prepare({ lastVersion: "1.6.99" }).version, "1.7.0");
});

test("an unknown step or last version stops", () => {
  stops({ step: "minor" }, /minor/);
  stops({ lastVersion: "1.6.0-beta" }, /1\.6\.0-beta/);
});

test("only the heading changes", () => {
  assert.equal(prepare().changelog, CHANGELOG.replace("\n## Další verze (nevydáno)\n", "\n## 1.7.0 – 2026-12-30\n"));
});

test("Windows line endings stay", () => {
  const crlf = CHANGELOG.replaceAll("\n", "\r\n");
  assert.equal(prepare({ changelog: crlf }).changelog, crlf.replace("\r\n## Další verze (nevydáno)\r\n", "\r\n## 1.7.0 – 2026-12-30\r\n"));
});

test("the notes are the whole section without its heading", () => {
  assert.equal(prepare().notes, UNRELEASED.slice(UNRELEASED.indexOf("\n") + 1));
});

test("without an unreleased section there is nothing to release", () => {
  stops({ changelog: INTRO + RELEASED }, /no section "## Další verze \(nevydáno\)"/);
});

test("an empty unreleased section stops", () => {
  stops({ changelog: INTRO + "## Další verze (nevydáno)\n\n" + RELEASED }, /no bullets/);
  stops({ changelog: INTRO + "## Další verze (nevydáno)\n\n**Co je nového**\n\n**What's new**\n\n" + RELEASED }, /no bullets/);
  stops({ changelog: INTRO + "## Další verze (nevydáno)\n- not under a language\n\n" + RELEASED }, /no bullets/);
});

test("two unreleased sections stop: the second would never be released", () => {
  stops({ changelog: INTRO + UNRELEASED + UNRELEASED + RELEASED }, /more than one/);
});

test("different numbers of Czech and English bullets stop", () => {
  stops({ changelog: CHANGELOG.replace("- second\n", "") }, /3 Czech.*2 English/);
  stops({ changelog: CHANGELOG.replace("**What's new**\n- first\n  - nested\n- second\n", "") }, /3 Czech.*0 English/);
});

// the publishing failed after the changelog was saved to main: it has 1.7.0, but there is no tag v1.7.0
const SAVED = INTRO + UNRELEASED.replace("## Další verze (nevydáno)", "## 1.7.0 – 2026-12-29") + RELEASED;

test("a version without a tag is released again, unchanged, whatever the step", () => {
  for (const step of ["last", "middle", "first"]) {
    const r = prepare({ changelog: SAVED, step });
    assert.equal(r.version, "1.7.0");
    assert.equal(r.changelog, SAVED);
    assert.equal(r.notes, prepare().notes);
  }
  const empty = SAVED.replace("## 1.7.0", "## Další verze (nevydáno)\n\n## 1.7.0");
  assert.equal(prepare({ changelog: empty }).changelog, empty);
});

test("new bullets next to a version without a tag stop and name the section they belong to", () => {
  stops({ changelog: SAVED.replace("## 1.7.0", UNRELEASED + "## 1.7.0") }, /move.*"## 1\.7\.0 – 2026-12-29"/i);
});

test("the day is the Czech one", () => {
  assert.equal(czechDay(new Date("2026-12-31T23:30:00Z")), "2027-01-01");
  assert.equal(czechDay(new Date("2026-07-01T21:59:00Z")), "2026-07-01");
  assert.equal(czechDay(new Date("2026-07-01T22:00:00Z")), "2026-07-02");
});
