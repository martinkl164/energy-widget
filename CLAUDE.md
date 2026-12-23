# HDO widget

Android home-screen widget showing ČEZ HDO tariff times. Shared as an APK with a few friends through GitHub Releases, not Google Play.

## Czech first
Write user-facing text in Czech first, English second. Keep each pair in sync:
- README.md (CZ) ↔ README.en.md (EN)
- navod-instalace.html (CZ) ↔ install-guide.html (EN). After editing either, regenerate its PDF:
  `msedge --headless=new --no-pdf-header-footer --print-to-pdf=<abs>.pdf file:///<abs>.html`
- index.html: Czech in the markup, English in its script's EN dictionary. `tools/site.mjs` makes `/en/` from it and stops at a text without `data-t`/`data-ta`; mark one that is the same in both languages with `translate="no"`.

README, landing page and both guides keep the as-is / own-risk disclaimer and the step to turn Auto Blocker and unknown sources back on.

## Demo mirrors the Java
demo/index.html is a hand port of HdoSchedule, Segment, SignalRow, TariffStatus, WidgetModel, CalendarModel, HdoFormat, TariffBar, TariffDial, ScheduleSource and TimesDownload, and of what HdoWidget and MainActivity draw. Every change to that logic or text lands in the demo in the same change; the bar's looks are `TariffBar.Look` in Java and `BAR_LOOKS` in the demo. After a visual change, regenerate docs/img with `python tools/capture_images.py .` (it drives the installed Edge).

CI checks the port. `./gradlew testDebugUnitTest` rewrites the golden fixtures in app/src/test/fixtures (WidgetModelTest, CalendarModelTest, HdoFormatTest); commit them. Then `node tools/check_demo.mjs` runs the demo's `#region model` block against them and names every mismatched scenario and field. It also checks the texts of the small widget on the project page (index.html, `#region widget`). The TimesDownload and ScheduleSource ports, the choice of the signal and the drawing are outside the model block, so nothing checks them: try the download in the demo after changing it. Keep the block plain logic with no DOM; a new test scenario needs a named schedule (`schedule("name", …)`).

Sizes (text sp, bar dp, ring dp, period counts, min widths) live only in `demo/widget-sizes.js`: strict JSON in a one-line JS assignment. The demo loads it with a script tag, Gradle generates `WidgetSizesTable.java` from it for `WidgetModel.Sizes`. `LayoutSizesTest` also checks the layouts' bar and ring dp and every runtime-sized `textSize` sp against it (reference form: the layout's 3×2 form if it serves one, else its only form). Change a size there, never in two places.

## Project site
`node tools/site.mjs` builds the site into the git-ignored `build/site`; preview it with `python -m http.server -d build/site`. The Pages workflow publishes that folder on every push to main, by hand and at the end of a release. Only files listed in `FILES` in tools/site.mjs are on the site: a new one goes there and in the list in tools/site.test.mjs, a new HTML page also in `PAGES` in both. `/en/` and sitemap.xml are generated, never committed.
After changing anything on the site run `node --test tools/site.test.mjs`. The builder and the test need the whole git history (sitemap dates).
Link to the English page as `/en/`; `?lang=en` only redirects links from before it existed.

## Changelog
Changelog.java is the only definition of a release heading (`## X.Y.Z – YYYY-MM-DD`); ChangelogTest names every heading in CHANGELOG.md it can't read, except `## Další verze (nevydáno)`. index.html has its own reader (`#region changelog`, plain logic with no DOM): change both together. After changing the notes of a released version, run `./gradlew testDebugUnitTest` and commit app/src/test/fixtures/changelog.json; `node tools/check_changelog.mjs` runs the page's reader against it.

## Releases
While working, add bullets under `## Další verze (nevydáno)` in CHANGELOG.md (create the section above the newest version if it is missing), the same number in Czech and English. Never write the version or the date yourself.
The READMEs' release section is the maintainer's guide: keep its steps and failure cases true when release.yml, pages.yml or tools/release.mjs change. The maintainer releases by running the "Release" workflow; there is nothing to type. `tools/release.mjs` holds the rules (next version, heading, notes, reasons to stop) and `node --test tools/release.test.mjs` tests them. The workflow tests, builds and signs, commits the changelog with its fixture to main, publishes, and calls the Pages workflow in a job of its own. versionCode comes from the version (X*10000+Y*100+Z).
The key in signing/ is permanent so that every update installs over the last one. If signing/ is missing, ask for the offline backup.

## Feedback
Feedback goes by email to support@hopsell.app. The app opens a prefilled email, which carries no EAN or ČEZ data.
