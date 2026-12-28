# Android verification

**0.1.0 debug (1)** is a local test build. Package `com.emirkuljanin.daynest.debug` supports Android 8 and newer. The delivered APK's SHA-256 is `0db12ac4ee699c08244e330df0b945af8749b817c84b01b9b2803af63824d7d4`. It is signed with a local debug key. Use fictional records. There is no backup or recovery yet.

## Scope

- Today, Diary, Meals and Goals use Jetpack Navigation 3. Compact windows use bottom tabs, wide windows can pair the diary and summary, and large windows use a rail. Back from a secondary tab returns to Today.
- Log, edit, move and remove servings. Save a complete meal section with a yield, search recent foods and reuse scaled combinations. The date picker covers today and the previous six days.
- Edit daily targets, log water and opt in to a daily GLP-1 appetite check-in. The switch and appetite entry leave numeric goals alone. Records stay in app-private SQLite.

## Checks

Run the [Gradle tasks](../README.md#build) from this repository with JDK 21. The APK is under `app/build/outputs/apk/debug/`.

| Check | Evidence for this build |
| --- | --- |
| Build | `testDebugUnitTest lintDebug assembleDebug` passed. Also rebuilt a clean copy of the Git-visible files using the local SDK and cached dependencies, without local.properties, earlier build outputs or Gradle task cache. |
| Tests | 7 passed. JVM tests covered quantity parsing, scaling, missing values and pane geometry. Robolectric on API 35 covered database reopen, edits, meal reuse, day boundaries, support settings and a Compose navigation flow. |
| Lint | No errors. Three version notices in the project for Gradle, Activity and Window. |
| Permissions | `aapt dump permissions` on the delivered APK showed only its own dynamic receiver permission. No INTERNET permission. Manifest disables backup and rules exclude local records from backup and device transfer. |
| Android 14 emulator | Launched offline, entered fictional food and goals, changed window size during entry, added water, enabled support, saved a meal and checked persistence after force-stop. Confirmed system Back from Meals returns to Today. |
| Layout | Examined 720 × 1600 px at 300 dpi and 1140 × 820 px at 160 dpi on one emulator. Tests simulate vertical, horizontal and off-centre separating folds. |

## Manual handoff

1. Install and open the debug APK in airplane mode. Expect Today with no account, network prompt or preset goals on a fresh install.
2. Set a fictional calorie target of 1,950. Add a 150 kcal breakfast and 250 ml of water. Confirm 1,800 kcal remain. Activate GLP-1 support and check the calorie target remains 1,950.
3. Save Breakfast as a meal with a yield of one serving. Select yesterday and log half a serving from Meals. Expect 75 kcal on that day and the original 150 kcal today.
4. Reopen Daynest offline. Confirm both days, the meal and the targets are still present. Resize while typing in a new entry if possible.

## Open work

- Await Emir's manual result. No physical device, real hinge, accessibility service or network traffic trace has been tested. Airplane mode alone cannot establish the absence of outbound attempts.
- Build the personal product catalog, offline barcode matching, manual fallback and editable on-device label recognition. Current manual food entry and recent foods cover only part of that flow. Test first use offline and inspect traffic separately.
- After Emir accepts a stable baseline, publish Android separately and set up [agent-confidence](https://github.com/emirkuljanin/agent-confidence) and GitHub Actions following [the-one-ring](https://github.com/emirkuljanin/the-one-ring). Include pinned actions, outgoing secret scans, formatting, static analysis, Android lint, Konsist layer rules, unit tests, Roborazzi verification for compact and wide screens, and an APK job after checks pass.
- Native Swift is a separate project after this proof of concept. Workouts and optional step import remain deferred.
