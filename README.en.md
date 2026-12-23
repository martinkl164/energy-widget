[Česky](README.md) · **English**

# HDO widget: see when cheap electricity is on

An Android home-screen widget for ČEZ Distribuce customers with **HDO** (ripple-control dual tariff). It shows whether the **low tariff (NT)** is on right now, when it switches next, and today's whole schedule at a glance.

<p align="center">
  <img src="docs/img/widget-day.gif" width="456" alt="A whole day on the home screen: the widget turns green during the low tariff and dark during the high tariff, and the line for now moves along the bar">
</p>

<p align="center">
  <b><a href="https://martinkl164.github.io/energy-widget/?lang=en">Project page</a></b> ·
  <b><a href="https://martinkl164.github.io/energy-widget/demo/">Try the simulator</a></b> ·
  <b><a href="https://github.com/martinkl164/energy-widget/releases/latest/download/hdo-widget.apk">Download APK</a></b> ·
  <a href="install-guide.pdf">Install guide (PDF)</a>
</p>

> The app is in Czech: **NÍZKÝ TARIF** = low tariff is on, **Vysoký tarif** = high tariff, **do 14:30** = until 14:30, **NT 20:00–22:00** = low tariff from 20:00 to 22:00.

## What it does

The switching times change every day, and ČEZ publishes them only about a week ahead, behind a CAPTCHA. So the app keeps the work to **one short visit a week**:

1. **Once a week: type the code.** Enter your EAN (from the electricity bill) and the characters from the picture. The app downloads the next ~7 days for your HDO signal.
2. **The widget switches itself.** It schedules a redraw at every switch and at midnight, so it turns green exactly when the low tariff starts, with no internet needed. On Android 12+ that needs the exact-alarm permission (the app shows a button for it); without it the switch can come a few minutes late.
3. **On the last day of data, it tells you.** The same happens the day before a day ČEZ didn't publish. Tap the widget, type a new code, done.

## The widget

The widget has three looks. Pick one in the app under the ⋮ menu → Vzhled widgetu; the choice applies to every widget on the home screen.

<p align="center">
  <img src="docs/img/looks.png" width="840" alt="The three widget looks at 4×2 on a tall home screen, in low tariff: Barevný (a green card with the day bar), Ciferník (a dark card with a 24-hour ring showing 14:30) and Odpočet (a light card with a big “ještě 1 h”)">
</p>

- **Barevný** (coloured): the whole card in the tariff's colour, the day bar and the next low-tariff periods (the original look).
- **Ciferník** (dial): a dark card with the day as a ring and the next switch time in the middle, plus the time left and the next periods.
- **Odpočet** (countdown): a light card with a big time-left figure, the switch time under it and the day bar with an hour scale.

Each look has a layout for the widths 2×2, 3×2 and 4×2, each in a short and a tall form. The short form is for launchers with short cells (Pixel), the tall one for taller space (Samsung One UI, 4×3 and larger): larger times and dates, with the content reaching from the top to the bottom edge. On Android 12 and newer the launcher picks the one that fits the widget, also after a resize or a rotation. Older Android has one layout for both orientations, so it goes by the lower (landscape) height, so that the widget fits in both. With a large system font the widget gets a smaller layout in which the text fits in full.

Barevný is shown below. The bar is today from midnight to midnight: light blocks are the low tariff, the black-and-white line is now.

| Low tariff on | High tariff |
|---|---|
| <img src="docs/img/state-low.png" width="400" alt="Green widget: NÍZKÝ TARIF, do 14:30"> | <img src="docs/img/state-high.png" width="400" alt="Dark widget: Vysoký tarif, NT 20:00–22:00"> |
| **Data ending**: the bottom line asks for a refresh | **Expired**: tap to download new times |
| <img src="docs/img/state-ending.png" width="400" alt="Green widget with the warning Data jen do 18. 12."> | <img src="docs/img/state-expired.png" width="400" alt="Orange widget: Časy vypršely, Klepněte a obnovte, Platily do 16. 12."> |

## The app

<img src="docs/img/app-calendar.png" width="300" align="right" alt="App screen: a status card and a calendar of low-tariff times for seven days">

Tap the widget to open the app: what's on now, then one card per day with its low-tariff blocks and total hours.

- Today's past blocks are struck through, the running one is highlighted. The part of the day that has passed fades on the bar, in the widget and in the app.
- With valid times the calendar is right at the top. When the times are running out or missing, the download form moves to the top and the status card says so.
- Weekends are tinted; a day ČEZ didn't publish shows “chybí data”. If that day is today, the widget turns orange and asks for a refresh.
- Several HDO signals (boiler, heating)? Pick the one the widget should follow.
- The times are ČEZ Distribuce's plan. The tariff is actually switched by the HDO signal at the meter, and ČEZ may move the low-tariff window at any time (the total length stays). When a new download brings different times, the status card says “ČEZ změnil vaše časy” and the affected days get a “nové časy” tag. The bottom line shows when the times were downloaded.
- Only your EAN leaves the phone, and only to ČEZ.

<br clear="right">

## Try it in the browser

The [simulator](https://martinkl164.github.io/energy-widget/demo/) runs the same logic as the app. You can move the time or play a whole day, switch data scenarios (fresh, ending today, expired, just installed, missing tomorrow, missing today, a day with many switches, ČEZ changed the times), widget looks, widths and heights, and go through the download with a fake CAPTCHA.

[![The simulator: a phone with the widget next to time and scenario controls](docs/img/simulator.png)](https://martinkl164.github.io/energy-widget/demo/)

## Install

**Download:** [hdo-widget.apk](https://github.com/martinkl164/energy-widget/releases/latest/download/hdo-widget.apk) (always the newest version; Android 8+). Every version and what changed is on [Releases](https://github.com/martinkl164/energy-widget/releases). The app tells you itself when a new version is out. Send a bug or an idea from the link at the bottom of the app, or by email to support@hopsell.app.

Step-by-step guide for Samsung phones: [PDF](install-guide.pdf) · [web](https://martinkl164.github.io/energy-widget/install-guide.html). In Czech: [PDF](navod-instalace.pdf) · [web](https://martinkl164.github.io/energy-widget/navod-instalace.html). The APK is installed from a file, not from Google Play.

> [!WARNING]
> **Installing from a file means switching off some of your phone's protection.** To install the APK you have to turn off Samsung **Auto Blocker** and allow **Install unknown apps** for the app you open the file from. While they are off, your phone is less protected against harmful apps.
>
> - Turn them off only for the installation, and **turn both back on right after** (step 5 of the guide). The installed app keeps working with them on.
> - Leave Google Play Protect on.
> - Download the APK only from this repo's [Releases](https://github.com/martinkl164/energy-widget/releases) or take it directly from the author. Never install an APK from someone you don't know.
>
> You do this at your own risk. See [Disclaimer](#disclaimer).

## Build

Needs JDK 17+ and the Android SDK (path in `local.properties`, which is not committed).

```sh
./gradlew testDebugUnitTest assembleRelease
```

Release builds are signed with the key in `signing/` (`keystore.properties` + `.jks`). That folder is **not** in the repo and must never be. Without it the build produces an unsigned `app-release-unsigned.apk`. A local build is version `0.0.0-dev`; to install it over a released version, pass one higher than the latest release, e.g. `-PappVersion=1.6.1` after 1.6.0.

## Release

Versions are `X.Y.Z`, each part 0–99. The version comes from the release, not from a file: `versionName` is `X.Y.Z` and `versionCode` is `X*10000 + Y*100 + Z`, so every higher version installs over the previous one.

1. As you work, add changes to [CHANGELOG.md](CHANGELOG.md) under `## Další verze (nevydáno)`, Czech first, then English, with the same number of bullets in both. If the section isn't there, add it at the top. Don't write a version or a date. The bullets also appear in the app (⋮ → Co je nového) and on the project page.
2. On GitHub go to **Actions › Release › Run workflow** and run it. There is nothing to type: the workflow raises the middle number of the last version (1.6.0 → 1.7.0). For a small fix choose `last` (1.6.1), for a big release `first` (2.0.0).
3. The workflow puts the version and today's date in the changelog, runs the tests, builds and signs the APK, and checks that it is signed with the HDO key. Only then does it save the changelog to `main`, create tag `vX.Y.Z`, publish the release with `hdo-widget-X.Y.Z.apk` and `hdo-widget.apk`, and have the project page rebuilt. The download links always point to the newest release.
4. The summary of the run names the released version. Tell your friends. The app shows its version at the bottom of its screen.

If something is wrong (no bullets, a failing test, someone pushed to `main` meanwhile), the workflow stops before publishing anything and says why. Fix it and run it again. If only the publishing fails, run it again too: it releases the same version.

The unit tests also run on pushes to `main` and on pull requests, unless only documents change (`.github/workflows/test.yml`).

### One-time setup: signing secrets

In **Settings › Environments**, create the environment `release`. Under *Deployment branches and tags* choose **Selected branches** and add `main`. Add these environment secrets:

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | the `.jks` file as base64: `base64 -w0 signing/hdo-release.jks` (PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("signing\hdo-release.jks"))`) |
| `KEYSTORE_PASSWORD` | `storePassword` from `signing/keystore.properties` |
| `KEY_ALIAS` | `keyAlias` from the same file |
| `KEY_PASSWORD` | `keyPassword` from the same file |

Keep an offline backup of `signing/`. If the key is lost, no update can install over the app, and everyone has to uninstall it and install again.

The README images are recorded from the simulator: `python tools/capture_images.py .`

## Code

Plain Java, no dependencies, Android 8+ (minSdk 26).

| File | What it does |
|---|---|
| `TimesDownload` | the whole download: checks the EAN and the code, asks ČEZ, saves, reports and gets a new code; the screen only shows its state; no Android, unit-tested |
| `CezSession`, `CezApi` | one session with ČEZ (one code image, one attempt) and its HTTP version |
| `CezResponse` | reads ČEZ's answer: rows of times, or an error with a Czech text; no network, no Android, unit-tested |
| `SignalRow` | one row of times (signal, date, times), read from ČEZ's answer and from the saved data |
| `ScheduleSource` | saved rows, EAN and the chosen signal; parses the schedule from them once and keeps it; has the widget redrawn after a change; no Android, unit-tested |
| `ScheduleChanges` | the days whose times a new download changed (tested through `ScheduleSource`) |
| `HdoStore` | the file of saved data on the phone: the widget look, the update check and the storage for `ScheduleSource` |
| `HdoPrefs` | every key of the saved-data file in one place; existing ones never change, a test checks it |
| `HdoSchedule` | low-tariff blocks per day: is it on now, next switch, gaps in the data |
| `TariffClock` | Czech time for the widget and the app in any phone time zone: the time now, the minutes left and when a schedule time happens; no Android, unit-tested |
| `TariffStatus` | one status for the widget and the calendar: text, next redraw, data ending |
| `TariffBar` | draws the day bar; knows all its looks (Barevný, Odpočet, the calendar) |
| `WidgetStyle` | the widget looks (Barevný, Ciferník, Odpočet) and their saved keys |
| `WidgetModel` | what the widget shows: the form for its width and height (2×2, 3×2, 4×2 × short, tall), texts, visibility, and text, bar and ring sizes from one table per look, and the day picture for the bar and the ring with its spoken text; no Android, unit-tested |
| `WidgetLayout` | which layout belongs to a look and form |
| `TariffDial` | draws the 24-hour ring of the Ciferník look |
| `HdoWidget`, `WidgetAlarms` | copies the model onto the widget and schedules redraws (switches, midnight, the line for now; every minute for Ciferník and Odpočet) |
| `CalendarModel` | what the app screen shows: status card, days, footer; no Android, unit-tested |
| `HdoCalendar`, `MainActivity` | the app screen with the calendar |
| `Changelog`, `ChangelogActivity` | reads CHANGELOG.md and shows it in the app as Co je nového |
| `UpdateCheck` | the project links, and asking GitHub whether a new version is out |
| `Feedback` | the prefilled email to the author, without the EAN or ČEZ data |
| `HdoFormat`, `Segment` | Czech time and date texts; one low-tariff block of a day |

`demo/index.html` is a hand port of the same logic to JavaScript and is kept in sync with the Java code. CI checks this: the unit tests write golden fixtures to `app/src/test/fixtures`, and `node tools/check_demo.mjs` verifies that the simulator gives the same texts and sizes for every scenario. In the same way, `node tools/check_changelog.mjs` checks that the project page (`index.html`) reads the changelog like the app.

## Disclaimer

This is an unofficial hobby project, not affiliated with or endorsed by ČEZ Distribuce. Times come from their public “Časy spínání HDO” page and are shown for information only. They can be late, wrong or missing; the binding schedule is the one published by ČEZ Distribuce.

The app and this code are provided **“as is”, without warranty of any kind**, express or implied. You install and use them **at your own risk**. The author is not liable for any damage or loss arising from their use, including damage to your phone or data, security problems caused by turning off your phone's protection to install the app, or electricity costs.

## License

[MIT](LICENSE).
