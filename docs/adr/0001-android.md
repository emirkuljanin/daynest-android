# 1. Native project, builds and local storage

Proposed for the first Android build.

Daynest needs an independent Android repository, an offline first launch and a diary that survives restarts. The iOS project follows the Android proof of concept.

Use Kotlin and Jetpack Compose in a single Android application module with separate UI, domain and data packages. Construct the repository outside the UI, use a lifecycle ViewModel and keep calculation rules free of Android imports. Check the layers with Konsist once the stable baseline is ready.

Use Navigation 3 with typed tab entries, a saved selection and independent state for each top-level destination. Today is the start destination. Close dialogs before leaving a tab. Use window constraints for simultaneous content, and Jetpack WindowManager to keep controls clear of a reported separating hinge. Reconsider scene strategies once the scanner and recipe editor add nested routes.

Store the diary in app-private SQLite. Use explicit transactions for related changes, preserve entry snapshots and exclude local records from backups and transfer. Avoid remote SDKs and network permissions. The system database API avoids another compiler plugin for this small schema. Revisit Room if migrations and queries become more complex.

Use the Gradle wrapper, a version catalog and JVM 21. Keep the Android project buildable without sibling directories. Follow the reference project's separate static, unit, screenshot and APK jobs once stable. Kotlin Multiplatform and the ring project's native bindings would add platform coupling without supporting the requested independent builds.
