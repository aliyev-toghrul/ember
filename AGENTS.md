# Repository Guidelines

## Project Structure & Module Organization

EMBER is a native, offline Android habit tracker for personal use. The Android
application lives in `app/`. Kotlin source is under
`app/src/main/java/dev/toghrul/ember/`: `domain/` contains records and date rules,
`data/` owns Room persistence and backups, and `ui/` contains Compose screens.
Resources live in `app/src/main/res/`; local JVM and Robolectric tests are in
`app/src/test/`. Room schema history belongs in `app/schemas/`. Approved design,
implementation plans and verification evidence live in `docs/`.

## Build, Test, and Development Commands

Use Java 17 and an Android SDK with platform 35 and build-tools 35.0.0. Set
`sdk.dir` in the ignored `local.properties`, or configure `ANDROID_HOME`.

```bash
./gradlew testDebugUnitTest --no-daemon --max-workers=1
./gradlew lintDebug --no-daemon --max-workers=1
./gradlew assembleDebug --no-daemon --max-workers=1
```

These commands run local tests, inspect Android correctness, and produce
`app/build/outputs/apk/debug/app-debug.apk`. Use `adb install -r <apk>` with an
authorized connected device. Keep builds to one or two workers on this 8GB host.

## Coding Style & Naming Conventions

Use four-space Kotlin indentation, PascalCase classes/composables, camelCase
functions/properties, and snake_case Android resources. Keep UI text, comments
and configuration in English. Follow existing semantic theme colors; do not
introduce per-screen palettes. Keep database queries out of composables and
streak calculations independent of Android UI state.

## Testing Guidelines

JUnit 4 tests cover streaks, rankings and backup validation; Robolectric exercises
real Room operations. Name tests for observable behavior, such as
`missedDayResetsCurrentButPreservesBest`. Cover local-date boundaries, duplicate
completion, undo, invalid imports and persisted history. There is no coverage
percentage gate. Run relevant tests and lint before reporting success. Record
device/emulator checks separately from compilation results.

## Commit & Pull Request Guidelines

This project began without Git history. Prefer focused Conventional Commits,
for example `feat: add category filters`. PRs should explain resulting behavior,
link relevant issues, list exact validation commands and include screenshots for
visible changes. Exclude `.tooling/`, build outputs, signing keys, private backups
and `local.properties`. Keep versioned Room schemas when changing persistence.
