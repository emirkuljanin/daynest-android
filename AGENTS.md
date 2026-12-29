# Daynest Android

This independent repository builds the native Kotlin app. The iOS project will live in another repository after the Android proof of concept.

## Start here

Read [product](docs/product.md), [status](docs/status.md) and [decisions](docs/adr/README.md). For features use [add-feature](.agents/skills/add-feature/SKILL.md). Reusable skills come from [mobile-agent-skills](https://github.com/emirkuljanin/mobile-agent-skills/tree/530d9735e3aab16368b857a20caceb5a427e62f1) at that merged revision, groups workflow, mobile, kotlin and android with the agents target. Keep project-specific differences here. Ask before adding new shared skills, make the change upstream by PR, then update from reviewed revisions.

- Kotlin and Jetpack Compose in `app/src/main/kotlin/com/emirkuljanin/daynest`. UI goes through a ViewModel and repository. Keep domain calculations free of Android and database imports. Use constructor injection. SQLite stays in data.
- Preserve offline first launch, zero network permission, no analytics, no automatic backups, no accounts and no cloud services. Use fictional examples. Keep credentials, private data and real logs out of Git, Trello and screenshots.
- Test compact, expanded and resizable windows. Keep actions clear of separating hinges. No orientation locks. Preserve selection and work in progress across transitions. Strings live in resources.
- GLP-1 support is opt-in inside Goals. Never infer targets or treatment changes from medication or appetite.
- Use the Daynest Trello board. Check for the existing ticket first. Manage Backlog, To-Do, In progress and Done. Hand testable work to Emir in Testing with build, steps, results and limitations. Wait for his manual verdict. Flag questions with the orange Needs Emir label.
- Use short commit titles, a blank line and two brief bullets. Single author only. Omit attribution trailers. Commit focused changes locally as work progresses. Scan staged files with Gitleaks before each commit. Confirm before destructive data operations or publishing a release.

## Pull requests

1. Start each change, including documentation and CI, on a topic branch from an up-to-date `origin/main`. Never push directly to `main`.
2. Before each push, including updates to a PR, follow the [shared pre-push QA workflow](https://github.com/emirkuljanin/agent-confidence/blob/aa1442e574a229a1f5ea07e3a6ceb8521748a283/template/.agents/skills/pre-push-qa/SKILL.md). Scan the outgoing commits, run the applicable checks and get independent reviews for the commits being pushed. Use a fresh QA reviewer for documentation and both QA and code reviewers for code. Resolve findings, rerun checks and reviews after fixes, and record the result for the current commit. Follow these steps manually until the hooks are installed.
3. Push the reviewed branch and open or update its PR against `main`. Include the verification results and link the PR to the Trello card. Leave it open for Emir to review. Wait for his explicit approval of the latest revision before merge. Keep the separate manual testing handoff in Trello.

## Checks

[JDK 21 and the Gradle wrapper](README.md) are required. Pinned libraries, SDK levels and plugins are in [the version catalog](gradle/libs.versions.toml). Use one Gradle invocation at a time.

```sh
./gradlew :architecture-tests:test :app:verifyRoborazziDebug lintDebug assembleDebug
python tools/test_catalog_pack.py
```

Verify the final APK's manifest permissions. State which build, emulator or device checks passed and what was skipped. Konsist runs before Android builds. The Roborazzi verification task also runs the app unit tests. Record baselines only after intended visual changes and inspect the resulting PNGs. See [catalog formats](docs/catalog.md) for offline transfer. Add agent-confidence and GitHub Actions after stable approval.
