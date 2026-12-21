# HDO widget

Android home-screen widget showing ČEZ HDO tariff times. Shared as an APK with a few friends through GitHub Releases, not Google Play.

## Czech first
Write user-facing text in Czech first, English second. Keep each pair in sync:
- README.md (CZ) ↔ README.en.md (EN)
- navod-instalace.html (CZ) ↔ install-guide.html (EN). After editing either, regenerate its PDF:
  `msedge --headless=new --no-pdf-header-footer --print-to-pdf=<abs>.pdf file:///<abs>.html`
- index.html: Czech in the markup, English in its script's EN dictionary.

README, landing page and both guides keep the as-is / own-risk disclaimer and the step to turn Auto Blocker and unknown sources back on.

## Demo mirrors the Java
demo/index.html is a hand port of HdoSchedule, TariffStatus, TariffBar and the HdoWidget texts. Every change to that logic or text lands in the demo in the same change. After a visual change, regenerate docs/img with `python tools/capture_images.py .` (it drives the installed Edge).

CI checks the port. `./gradlew testDebugUnitTest` rewrites the golden fixtures in app/src/test/fixtures (WidgetModelTest, HdoFormatTest); commit them. Then `node tools/check_demo.mjs` runs the demo's `#region model` block against them and names every mismatched scenario and field. Keep that block plain logic with no DOM; a new test scenario needs a named schedule (`schedule("name", …)`).

Sizes (text sp, bar dp, ring dp, period counts, min widths) live only in `demo/widget-sizes.js`: strict JSON in a one-line JS assignment. The demo loads it with a script tag, Gradle generates `WidgetSizesTable.java` from it for `WidgetModel.Sizes`, and `LayoutSizesTest` checks the fixed dp values in the layout XML against it. It is the single source for everything the widget renders at runtime and for the fixed dp in the layouts; the `textSize` sp in layout XML are only defaults and the widget-picker preview (widget.xml), overridden at runtime and not checked. Change a size there, never in two places.

## Releases
To release: add a CHANGELOG.md section, then run the "Release" workflow with X.Y.Z. versionCode comes from the version (X*10000+Y*100+Z).
The key in signing/ is permanent so that every update installs over the last one. If signing/ is missing, ask for the offline backup.

## Feedback
Feedback goes by email to support@hopsell.app. The app opens a prefilled email, which carries no EAN or ČEZ data.
