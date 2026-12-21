# Project Link and Update Banner Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Close GitHub issue #1. The app links to the project page, and when a newer release exists it shows a banner that leads to the download.

**Architecture:** A new pure-Java class `UpdateCheck` holds the version logic and the one network call. The call reads the redirect of `github.com/…/releases/latest` (Location `…/releases/tag/vX.Y.Z`), so it needs no JSON or API token, and `org.json` stays out of the unit tests. `HdoStore` caches the latest version it has seen and when it last checked. `MainActivity` shows the banner from the cache straight away, and in `onResume` it checks again at most once every 24 h on the existing `network` executor.

**Tech Stack:** Java 17, Android SDK 36 / minSdk 26, plain `HttpURLConnection`.

**Testing:** the user tests by hand (decided 2026-12-20). No new unit tests. The existing JUnit tests and CI must stay green. Full spec: issue #2.

**Spec:** GitHub issue #1 "page link to the app": "Add page information to the app. Notify about newer version." The user chose (2026-12-20) an **in-app banner** when the app opens. No system notification, no new permission, no background job.

## Global Constraints

- Project page URL: `https://martinkl164.github.io/energy-widget/`
- Latest release URL: `https://github.com/martinkl164/energy-widget/releases/latest`
- APK download URL: `https://github.com/martinkl164/energy-widget/releases/latest/download/hdo-widget.apk`
- Release tags are `vX.Y.Z`, each part 0–99 (see `.github/workflows/release.yml`). Local builds are `0.0.0-dev`.
- All user-facing text in the app is Czech. Docs follow the repo's rule: README.md CZ, README.en.md EN, landing page CZ markup plus an EN dictionary.
- No new permissions in `AndroidManifest.xml` (`INTERNET` is already there). No new dependencies.
- The check must never show an error to the user. If it fails, nothing changes.
- Updating keeps settings: the preferences file `hdo` and the keys `ean`, `signals_json` and `signal` are not renamed, removed or reformatted. New keys are only added, with defaults.
- Code comments are in Czech, as in the rest of `app/src/main/java`.
- `demo/index.html` does not show the app footer or the version, so it needs no change.

## Review Focus

1. **Offline or GitHub unreachable when the app opens:** no message and no crash. A banner already cached from an earlier check still shows. Covered by Task 3, step 5 (manual, airplane mode).
2. **The user has just installed the new version:** the banner is gone on the next open, even offline, because cached latest == current. Manual: Task 3, step 5.
3. **Dev build `0.0.0-dev`:** never shows the banner. Manual: Task 3, step 5.
4. **Two-digit parts (`1.10.0` vs `1.9.0`):** must compare numerically. Manual: check the comparison logic by hand during review.
5. **No app can open the link** (no browser): the tap must not crash. Covered by Task 2: catch `ActivityNotFoundException`, show a Toast; manual check in Task 3, step 5.

---

### Task 1: `UpdateCheck` version logic

**Files:**
- Create: `app/src/main/java/cz/hdo/widget/UpdateCheck.java`

**Interfaces:**
- Produces:
  - `static final String PROJECT_URL`, `LATEST_URL` and `APK_URL`, with the values from Global Constraints.
  - `static String tagFromLocation(String location)` returns `"1.3.0"` for `…/releases/tag/v1.3.0`, absolute or relative. It returns `null` for null, for no match, or for a suffix such as `-beta`.
  - `static boolean isNewer(String latest, String current)` is true only when both are strict `X.Y.Z` and `latest > current`.
  - `static boolean shouldCheck(long lastCheckedMs, long nowMs)` is true when `lastCheckedMs == 0`, when 24 h or more have passed, or when `lastCheckedMs > nowMs` (the clock moved back).
  - `static String fetchLatestVersion() throws IOException`. This is the network call, done in step 5.

- [ ] **Step 1: Implement the URLs, `tagFromLocation`, `isNewer` and `shouldCheck`**

Use the strict regex `(0|[1-9]\d?)\.(0|[1-9]\d?)\.(0|[1-9]\d?)` from `app/build.gradle`. Compare `X*10000+Y*100+Z`, the same number as versionCode. `tagFromLocation` matches `/releases/tag/v(<that regex>)$`.

- [ ] **Step 2: Implement `fetchLatestVersion()`**

Send a GET to `LATEST_URL` with `setInstanceFollowRedirects(false)`, timeouts of 10 s connect and 10 s read, and `User-Agent: hdo-widget`. A 3xx response returns `tagFromLocation(getHeaderField("Location"))`, which can be `null`. Any other status throws `IOException`. Always `disconnect()`. Task 3, step 5 checks it on a device.

- [ ] **Step 3: Build.** Run `./gradlew testDebugUnitTest assembleDebug`. Expected: BUILD SUCCESSFUL, and the existing tests still pass.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/cz/hdo/widget/UpdateCheck.java
git commit -m "Add release version check logic"
```

### Task 2: Project page link in the footer

**Files:**
- Modify: `app/src/main/res/layout/activity_main.xml`: below `@+id/version`, add a TextView `@+id/project_link`
- Modify: `app/src/main/java/cz/hdo/widget/MainActivity.java`: `onCreate` and `showVersion()`

**Interfaces:**
- Consumes: `UpdateCheck.PROJECT_URL`
- Produces: `private void openLink(String url)` in `MainActivity`. It sends `Intent.ACTION_VIEW` and catches `ActivityNotFoundException` with the Toast "Odkaz nejde otevřít, chybí prohlížeč.". Task 3 uses it.
- Produces: `private String versionName()` returns `versionName`, or `""` on `NameNotFoundException`. `showVersion()` uses it, and so does Task 3.

- [ ] **Step 1: Add the link view.** Text "Stránka projektu a návod", color `@color/text_ok`, 14sp, centered, `minHeight="48dp"` (touch target), `gravity="center"`. Clicking it calls `openLink(UpdateCheck.PROJECT_URL)`.
- [ ] **Step 2: Extract `versionName()`** from `showVersion()`. The behaviour stays the same.
- [ ] **Step 3: Build.** Run `./gradlew testDebugUnitTest assembleDebug`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 4: Commit:** `git commit -m "Link the project page from the app"`.

### Task 3: Update banner

**Files:**
- Modify: `app/src/main/java/cz/hdo/widget/HdoStore.java`: two new keys and three methods
- Modify: `app/src/main/res/layout/activity_main.xml`: the banner card between the title TextView and `@+id/status`
- Modify: `app/src/main/java/cz/hdo/widget/MainActivity.java`

**Interfaces:**
- Consumes: `UpdateCheck.isNewer`, `shouldCheck`, `fetchLatestVersion`, `APK_URL` and `LATEST_URL` (Task 1). `openLink` and `versionName` (Task 2). The existing `runInBackground` and `onUi`.
- Produces in `HdoStore`:
  - `static String latestVersion(Context c)` returns `""` by default (key `latest_version`).
  - `static long updateCheckedAt(Context c)` returns `0` by default (key `update_checked_at`).
  - `static void saveLatestVersion(Context c, String version, long checkedAtMs)`.

- [ ] **Step 1: Store methods** in `HdoStore`, following the style of the existing keys.
- [ ] **Step 2: Banner layout.** A `LinearLayout @+id/update_banner` with `bg_card`, vertical, padding 16dp, marginBottom 16dp, `visibility="gone"`. It contains:
  - `@+id/update_title`, bold 18sp `@color/text`: "Je tu nová verze %s"
  - `@+id/update_text`, 14sp `@color/text_secondary`: "Máte verzi %s. Stáhněte novou a otevřete soubor. Aplikace se aktualizuje a nastavení i stažené časy zůstanou."
  - `@+id/update_download`, `ButtonPrimary`: "Stáhnout novou verzi". It opens `APK_URL`.
  - `@+id/update_notes`, `ButtonSecondary`, marginTop 8dp: "Co je nového". It opens `LATEST_URL`.
- [ ] **Step 3: `private void showUpdateBanner()`** sets the banner visible only if `isNewer(HdoStore.latestVersion(this), versionName())`, and fills in both texts. Call it from `onCreate`, so a cached version shows at once, even offline.
- [ ] **Step 4: `private void checkForUpdate()`**, called from `onResume`. It returns early unless `shouldCheck(HdoStore.updateCheckedAt(this), System.currentTimeMillis())`. Otherwise it runs `runInBackground`. On a non-null result it calls `saveLatestVersion(…, now)` and then `onUi(this::showUpdateBanner)`. On `null` or `IOException` it saves nothing, so the next open tries again, and it shows nothing.
- [ ] **Step 5: Check on a device or emulator.**
  - Build `./gradlew assembleDebug -PappVersion=1.1.0` and `adb install -r app/build/outputs/apk/debug/app-debug.apk`. Expected: the banner says "Je tu nová verze 1.2.0" and "Máte verzi 1.1.0". "Stáhnout novou verzi" downloads `hdo-widget.apk` in the browser. "Co je nového" opens the v1.2.0 release page. "Stránka projektu a návod" opens the landing page.
  - Turn on airplane mode, then run `adb shell pm clear cz.hdo.widget` and open the app. Expected: no banner, no error, and the app works as usual.
  - Reinstall the 1.1.0 build, open it online (the banner shows), close it, turn on airplane mode and open it again. Expected: the banner still shows, read from the cache.
  - Build `-PappVersion=1.2.0` and install it over. Expected: no banner, even in airplane mode.
  - **Update keeps settings (release-signed APKs, because debug can't install over release):** install the released `hdo-widget-1.2.0.apk`, enter the EAN, download times, pick a non-default signal if there is one, add the widget and grant the exact-alarm permission. Then build `./gradlew assembleRelease -PappVersion=1.3.0` (with signing/ present) and `adb install -r app/build/outputs/apk/release/app-release.apk`. Expected: the widget redraws correctly without opening the app. In the app, the EAN, the times, the chosen signal and the permission are kept, and the banner is gone. Do this on an emulator or a test phone, not a friend's phone.
- [ ] **Step 6: Run `./gradlew testDebugUnitTest assembleDebug`** and expect BUILD SUCCESSFUL. Then commit: `git commit -m "Show a banner when a newer release is out"`.

### Task 4: Changelog and docs

**Files:**
- Modify: `CHANGELOG.md`: add a section `## 1.3.0 – <release date>` above `## 1.2.0`, Czech first and then English, like 1.2.0
- Modify: `README.md` and `README.en.md`: one sentence after the **Stažení** / **Download** line
- Modify: `index.html`: `dlNote` in the CZ markup (line ~179) and in the EN dictionary (line ~238)

- [ ] **Step 1: CHANGELOG.** CZ: "Když vyjde nová verze, aplikace to při otevření ukáže a nabídne stažení." and "Dole v aplikaci je odkaz na stránku projektu s návodem." EN: "When a new version is out, the app says so when opened and offers the download." and "The bottom of the app links to the project page with the install guide." Add the same install note as in 1.2.0.
- [ ] **Step 2: README CZ/EN and landing page.** CZ: "Aplikace sama ukáže, když vyjde nová verze." EN: "The app tells you itself when a new version is out." On the landing page, append it to `dlNote` in both languages.
- [ ] **Step 3: Commit:** `git commit -m "Document the update banner and project link"` with the trailer `Closes #1`. The issue closes when it reaches main.

The release (Actions › Release › Run workflow, `1.3.0`) is the user's step after the merge. Friends on 1.2.0 won't see a banner for 1.3.0, because the check first ships in 1.3.0. Announce that one by hand.
