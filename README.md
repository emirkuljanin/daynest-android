# Daynest for Android

A native, offline-first nutrition diary in Kotlin and Jetpack Compose. This is a local proof of concept for testing. Start with an empty diary and enter your own goals. Test with fictional records. Uninstalling removes app data and there is no recovery feature yet.

## Build

Open this directory in Android Studio. Use JDK 21 for Gradle, install Android SDK Platform 37.2 and Build Tools 36.1.0, and point `ANDROID_HOME` or an ignored `local.properties` at the SDK. The first build needs repository access for tool and library downloads. The installed app runs offline.

Run from the directory containing `settings.gradle.kts`.

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

On macOS or Linux use `./gradlew` with the same tasks. Find the debug build at `app/build/outputs/apk/debug/app-debug.apk`. It uses a separate debug application ID and supports Android 8 and above. The debug signing key is local to the machine.

## Try it

1. In airplane mode, launch Daynest. Select **Set goal** and enter test targets. The GLP-1 support switch is optional.
2. Tap **+** beside Breakfast. Enter a fictional food, calories per serving and quantity. Fill in macros when known.
3. Open **Diary**. Edit an entry or save the entire section as a meal. Set the recipe yield. Reuse a fraction of it from **Meals**.
4. Change the day from the calendar. Add water or log a serving. Reopen the app and check that each day retained its records.
5. Resize with an editor open. A wide window shows related information alongside the main screen. Large windows use a side rail.

See [screen behaviour](docs/product.md), [status and verification](docs/status.md) and [architecture decisions](docs/adr/README.md).
