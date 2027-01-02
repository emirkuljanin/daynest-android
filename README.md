# Daynest for Android

A native, offline-first nutrition diary in Kotlin and Jetpack Compose. This is a local proof of concept for testing. Start with an empty diary and enter your own goals. Test with fictional records. Uninstalling removes app data. You can export and restore the [product catalog](docs/catalog.md). The rest of your diary has no backup yet.

## Build

Open this directory in Android Studio. Use JDK 21 for Gradle, install Android SDK Platform 37.2 and Build Tools 36.1.0, and point `ANDROID_HOME` or an ignored `local.properties` at the SDK. The first build needs repository access for tool and library downloads. The installed app runs offline.

Run from the directory containing `settings.gradle.kts`.

```powershell
.\gradlew.bat :architecture-tests:test :app:verifyRoborazziDebug lintDebug assembleDebug
```

Konsist checks architecture before app builds. Roborazzi compares the app against reviewed screenshots and runs the other app tests. For intended visual changes run `./gradlew :app:recordRoborazziDebug`, inspect the changed files in `app/src/test/screenshots` and run verification again. The 0.5% threshold follows [the-one-ring](https://github.com/emirkuljanin/the-one-ring). Use `python tools/test_catalog_pack.py` for the optional desktop converter.

On macOS or Linux use `./gradlew` with the same tasks. Find the debug build at `app/build/outputs/apk/debug/app-debug.apk`. It uses a separate debug application ID and supports Android 8 and above. The debug signing key is local to the machine.

## Try it

1. In airplane mode, launch Daynest. Select **Set goal** and enter test targets. The GLP-1 support switch is optional.
2. Tap **+** beside Breakfast. Enter a fictional food, calories per serving and quantity. Fill in macros when known.
3. Open **Diary**. Edit an entry or save the entire section as a meal. Set the recipe yield. Reuse a fraction of it from **Meals**.
4. Change the day from the calendar. Add water or log a serving. Reopen the app and check that each day retained its records.
5. Resize with an editor open. A wide window shows related information alongside the main screen. Large windows use a side rail.
6. Open **Meals → Barcode catalog** to create or import a food, then log it by barcode. See [catalog files and a sample](docs/catalog.md). Choose **Scan barcode** for the camera or **New product → Scan nutrition label** to review values from an English label. See [offline scanning](docs/scanning.md) for supported inputs and manual options.

See [screen behaviour](docs/product.md), [status and verification](docs/status.md) and [architecture decisions](docs/adr/README.md).

## License

Daynest for Android is available under the [MIT License](LICENSE.md). Keep the copyright and permission notice when redistributing copies or substantial portions of the software.

Third-party tools and libraries retain their own licenses. The Gradle wrapper includes its Apache 2.0 license. The [catalog guide](docs/catalog.md) covers the separate terms and attribution for imported food data.
