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

## Ember V1.1 Invariants & Operational Rules

### 1. Harness, State & Provenance
- Read `harness/PROJECT_STATE.md`, `harness/SPRINT_PLAN.md`, `harness/KNOWN_ISSUES.md`, and `harness/ACCEPTANCE_CRITERIA.md` before starting milestone work; log decisions in `harness/DECISIONS.md` and verification runs in `harness/RUN_LOG.md`.
- Legacy root `progress.md` is an archived `v0.1`–`v0.2` history ledger from the `v0.5.0` baseline; keep it untouched.

### 2. Originals Preservation & Privacy
- Never modify `/home/jowker/Projects/ember`, `/home/jowker/Projects/ember-worktrees/*`, or `.tooling/personal-production/*`.
- Any read-only inspection of original SQLite databases MUST use `?immutable=1` URI mode (`sqlite3.connect("file:...?immutable=1", uri=True)`).
- Never commit raw personal task/session strings, OAuth credentials, or tokens in code, docs, or test fixtures.

### 3. Scientific & Analytical Guardrails
- `NULL != 0` everywhere: unrecorded ratings, missing check-ins, migrated `v4`/`v5` session covariates, and unavailable/locked Android telemetry MUST remain `NULL` / `Not recorded`.
- Exclude migrated `v4`/`v5` sessions from V1.1 study covariate denominators (`docs/research/experiment-protocol.md`).
- Suppress inferential/CI readouts when `n < 5`. Never invent composite "productivity scores" or causal claims.

### 4. UI & Anti-Slop Rules
- Follow `docs/UI_DESIGN_REFERENCES.md` and `docs/architecture/v1.1-architecture.md`: Obsidian Dark + Daylight Light parity, `fontFeatureSettings = "tnum"` on numeric readouts, tactile tick-ruler steppers with `Not recorded / Skip`, `rememberFocusMotionEnabled()`, `48.dp` minimum touch targets, TalkBack/keyboard accessibility, and the anti-slop checklist.
- Never run `npx skills add` or install external unverified UI kits or MCP servers.

### 5. Build, Host Resource & Sandbox Rules
- Always pass `--offline --no-daemon --max-workers=1` to `./gradlew` on this 8GB RAM / Intel HD 4400 host. Note `.github/workflows/android.yml:49` uses `-XX:MaxMetaspaceSize=768m` for `testDebugUnitTest` while `gradle.properties:1` sets `384m`.
- Never delete or corrupt `.gradle/`. If `~/.gradle` is a read-only bind mount inside a container sandbox, use a writable `GRADLE_USER_HOME` with `GRADLE_RO_DEP_CACHE=/home/jowker/.gradle/caches` and the cached Gradle 8.12.1 distribution (same pattern as `e2e/run_e2e.sh`).

### 6. Sibling `e2e/` Preservation
- Never modify, refactor, or delete `e2e/` during `:app` feature sprints.
- Run baseline `:app` tests without `--init-script`; run opaque-box E2E verification via `bash e2e/run_e2e.sh`.

### 7. Delivering an APK to the phone (lessons from rc1–rc4)
- Ship only `./gradlew assemblePreview --offline --no-daemon --max-workers=1` → copy to `dist/Ember-<version>-preview.apk` + `.sha256`.
  Package `dev.toghrul.ember.next` ("Ember 1.1"), signed with `~/.android/debug.keystore` (SHA-1 `CF:7D:F0:5F:…:74:3F`).
  The Google OAuth Android client is registered for exactly this package + SHA-1.
- Never hand over `app-debug.apk` (`dev.toghrul.ember`): Google Tasks fails for every account (code 10). This caused "does not connect" before rc4.
- Check before delivery: `build-tools/35.0.0/aapt2 dump badging <apk>` (package, versionCode) and `apksigner verify --print-certs <apk>` (SHA-1).
- Bump `versionCode`/`versionName` in `app/build.gradle.kts` for each delivery so it installs as an Update.
- The phone gets APKs via Blip: `setsid nohup /usr/bin/blip --file=<apk>`; the user picks the device.

### 8. Test-run lessons
- `--tests` filters only the task right before it: `./gradlew assembleDebug testDebugUnitTest --tests '*X*'`.
- Full gate takes ~15 min: run it in the background, never under a short `timeout`.
- Robolectric Compose render tests: give the window the test size via `RuntimeEnvironment.setQualifiers("w<dp>dp-h<dp>dp-xhdpi")`
  (no manual `view.measure` to another size), destroy the previous activity before the next render, and drain the main
  looper with a capped `runOneTask()` loop + `assertTrue(isIdle)` instead of `idleFor` (see `TodayColumnsRenderTest`).
