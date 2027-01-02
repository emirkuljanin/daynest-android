# Android verification

## 0.3.0 debug (3)

The Android proof of concept now has [on-device scanning](scanning.md) in Meals → Barcode catalog. It still supports Android 8 with local file selection for scans from Android 9. The earlier [catalog](catalog.md), diary and goal features remain available. The universal debug APK is about 54 MB. Source is public. All new changes go through independent review and a pull request for Emir's approval. Stable acceptance, repository hooks and CI are pending.

**Automated checks.** The offline Gradle build, lint, 42 app tests including 13 Roborazzi comparisons, three Konsist checks and two desktop catalog packer tests passed during development. The empty and populated catalog baselines changed intentionally. Regression coverage includes equivalent codes, reviewed sources, late results, cancellation, crop retries and background rotation. Lint reported no errors. The final offline check reported one Gradle version notice. The debug APK requests camera access and its app-specific receiver permission. Neither INTERNET nor ACCESS_NETWORK_STATE is present.

**Android 14 emulator, development builds.** In airplane mode before first use, denied camera access and decoded a fictional EAN from a local image. The English panel produced 380 kcal, 14 g protein, 55 g carbohydrate and 11 g fat. Selected per 100 g and saved. After a force-stop a second scan opened the saved product for review. Allowed the camera on retry, resized the live preview and checked disconnection in the background. A virtual camera capture survived resizing. A frame with no nutrition text offered a retry. Returning to manual entry retained a typed barcode.

**Limits.** After reconnection, Android network counters showed no bytes attributed to the app during a short scan check. The resolved debug dependencies contained no ML Kit, Firebase or Play services. These checks exclude neither delegated nor delayed traffic. A release audit, physical printed codes and labels, real fold transitions, accessibility services, low-end phones and non-English panels remain unverified. The native image tests used synthetic files and the emulator's virtual scene. They did not exercise a printed barcode through the camera.

**Manual handoff.** Follow the [scanner test steps](scanning.md#verification) and the catalog and diary regression steps below with fictional data. Await Emir's verdict. Personal stats, workout estimates, full diary backup and Swift remain future work.

<details>
<summary>0.2.0 verification and regression steps</summary>

This record predates the scanner. See the current build above for publication and scanning progress.

**0.2.0 debug (2)** is a local test build. Package `com.emirkuljanin.daynest.debug` supports Android 8 and newer. The delivered APK's SHA-256 is `19859c7fc5f9d72e0ece333209090f6851c6347aa50028e3f8e196584bb4fc9e`. This is an update to 0.1.0 using the same debug key. Use fictional records. Product transfer is available. Full diary backup remains pending.

## Scope

- Today, Diary, Meals and Goals use Jetpack Navigation 3. Compact windows use bottom tabs, wide windows can pair the diary and summary, and large windows use a rail. Back from a secondary tab returns to Today.
- Log, edit, move and remove servings. Save a complete meal section with a yield, search recent foods and reuse scaled combinations. The date picker covers today and the previous six days.
- Edit daily targets, log water and opt in to a daily GLP-1 appetite check-in. The switch and appetite entry leave numeric goals alone. Records stay in app-private SQLite.
- The personal barcode catalog supports typed codes, product editing and logging by serving, grams or millilitres. [Import and export](catalog.md) includes Daynest JSON and filtered Open Food Facts files, plus a local desktop packer for USDA Branded Foods CSV archives.

## Checks

Run the [Gradle tasks](../README.md#build) from this repository with JDK 21. The APK is under `app/build/outputs/apk/debug/`.

| Check | Evidence for this build |
| --- | --- |
| Build | `:architecture-tests:test :app:verifyRoborazziDebug lintDebug assembleDebug` passed offline with cached dependencies. The earlier 0.1.0 foundation was also built in a separate clean source copy. |
| Tests | 27 app tests including 13 Roborazzi screenshots and two Compose workflows. 3 architecture checks passed. Two additional Python packer tests passed on synthetic fixtures. |
| Regression checks | Verified a changed calorie fixture fails screenshot comparison and restored the original. The import rule caught a SQLite dependency in a ViewModel. The storage layer now handles it. |
| Lint | No errors. Three version notices in the project for Gradle, Activity and Window. |
| Permissions | `aapt dump permissions` on the delivered APK showed only its own dynamic receiver permission. No INTERNET permission. Manifest disables backup and rules exclude local records from backup and device transfer. |
| Android 14 emulator | In airplane mode, installed 0.1.0 then updated to 0.2.0. Checked Android's document picker, imported three fictional records with one duplicate and one invalid row, exported JSON, previewed it again and verified zero new records. Logged 50 units of a 380 kcal per 100 product and confirmed 190 kcal after force-stop. The final build also read the converter output and retained the catalog. |
| Layout | Examined 720 × 1600 px at 300 dpi and 1140 × 820 px at 160 dpi on one emulator. Tests simulate vertical, horizontal and off-centre separating folds. |

## Manual handoff

Start with fictional records. Install the APK over the previous local debug build. In Meals → Barcode catalog, import the [sample file](../tools/fixtures/sample-foods.tsv). On an empty catalog expect three additions, one duplicate and one invalid row. Cancel once to check that no changes were made. Repeat and confirm. Find 00000042, log 50 label units and check for a 190 kcal increase. Change the product and verify the existing entry stays at 190. Export to local JSON and re-import. Expect all three codes to be skipped.

### Diary regression check

1. Install and open the debug APK in airplane mode. Expect Today with no account, network prompt or preset goals on a fresh install.
2. Set a fictional calorie target of 1,950. Add a 150 kcal breakfast and 250 ml of water. Confirm 1,800 kcal remain. Activate GLP-1 support and check the calorie target remains 1,950.
3. Save Breakfast as a meal with a yield of one serving. Select yesterday and log half a serving from Meals. Expect 75 kcal on that day and the original 150 kcal today.
4. Reopen Daynest offline. Confirm both days, the meal and the targets are still present. Resize while typing in a new entry if possible.

</details>

## Publication and review

The [initial Android source](https://github.com/emirkuljanin/daynest-android/commit/3620f72c51aaa94e126a3b28f513ca7d1581c3cd) is public. The debug build still awaits manual acceptance. Further updates follow the [pull request workflow](../AGENTS.md#pull-requests), including independent review before each push and Emir's approval before merge.

## Open work

- Await Emir's manual result. No physical device, real hinge, accessibility service or network traffic trace has been tested. Airplane mode alone cannot establish the absence of outbound attempts.
- Verify physical capture and inspect delegated traffic separately. The current format checks use synthetic extracts. The full public catalogs have not been processed.
- After Emir accepts a stable baseline, set up [agent-confidence](https://github.com/emirkuljanin/agent-confidence) hooks and GitHub Actions following [the-one-ring](https://github.com/emirkuljanin/the-one-ring). Include pinned actions, outgoing secret scans, formatting, static analysis, Android lint, the existing Konsist and Roborazzi checks, unit tests and an APK job after checks pass.
- [Personal stats and goal suggestions](https://trello.com/c/ONChUoTU/7-add-optional-personal-stats-and-daily-goal-suggestions) are on the roadmap. Targets remain manual in this build.
- Native Swift is a separate project after this proof of concept. The [workout selector](https://trello.com/c/oTpuWWlY/8-choose-a-workout-and-estimate-calories-per-minute-offline) is in the backlog. Optional step import remains deferred.
