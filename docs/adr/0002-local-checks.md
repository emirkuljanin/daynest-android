# 2. Local architecture and screenshot checks

Proposed. The Android repository needs checks before a remote or CI exists.

Use test-only [Konsist](https://docs.konsist.lemonappdev.com/) in a separate JVM module. The app pre-build depends on its tests. Track Kotlin and manifest inputs so editing a source reruns them. Check imports, ViewModel placement and the local-only manifest. Keep source parsing outside the app classpath.

Use [Roborazzi](https://github.com/takahirom/roborazzi) with native Robolectric graphics and synthetic data. Store reviewed reference PNGs under app/src/test/screenshots. Run verification separately from recording. Emulator captures alone cannot flag future changes.

See [layer tests](../../architecture-tests/src/test/kotlin/LayerTest.kt) and [screen checks](../../app/src/test/kotlin/com/emirkuljanin/daynest/ScreenshotTest.kt). Revisit if renderer differences across hosts or pre-build cost become significant.
