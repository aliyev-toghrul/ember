Latest update: [Ember 0.2 verification](verification-v02.md). The original 0.1 evidence follows.

# EMBER verification — 2026-10-21

## Build and automated checks

Executed from `/home/jowker/Projects/ember`:

```bash
./gradlew assembleDebug testDebugUnitTest lintDebug --no-daemon --max-workers=1
```

Result: **BUILD SUCCESSFUL**, 55 actionable tasks (15 executed, 40 up-to-date).
All **29 tests passed**, with zero failures/errors.

| Suite | Result |
| --- | --- |
| UiRenderTest | 1 passed |
| BackupTest | 13 passed |
| DatabaseTest | 5 passed |
| StatisticsTest | 10 passed |

Lint: **0 errors**, 9 non-blocking warnings. 8 warnings are
`GradleDependency` notices that newer library versions exist; remaining notices: DataExtractionRules; this project
intentionally pins compatible versions for compile SDK 35. The backup advisory
remains recorded despite explicit `allowBackup=false`, `fullBackupContent=false`
and modern extraction exclusions; it is not suppressed. No lint baseline or
error suppression was added. The initial API-27 navigation style issue was fixed
while retaining minimum API 26. Explicit Android 12+ extraction exclusions accompany
`allowBackup=false` so manual exports remain the data-transfer mechanism.

The combined build emitted a JVM metaspace warning near its configured 384 MiB cap,
but completed successfully. Prefer the separate build/test/lint commands in README
on memory-constrained machines. Packaging retained symbols in
`libandroidx.graphics.path.so`; this is a debug-symbol stripping notice, not a
signing or installation failure.

## APK verification

```bash
.tooling/android-sdk/build-tools/35.0.0/apksigner verify --verbose app/build/outputs/apk/debug/app-debug.apk
.tooling/android-sdk/build-tools/35.0.0/zipalign -c 4 app/build/outputs/apk/debug/app-debug.apk
.tooling/android-sdk/build-tools/35.0.0/aapt dump badging app/build/outputs/apk/debug/app-debug.apk
```

Signature verification and alignment passed. APK Signature Scheme v2, one signer.
Package `dev.toghrul.ember`, version `0.1.0` (code 1), minimum SDK 26, target SDK 35.
ABIs: arm64-v8a, armeabi-v7a, x86, x86_64. No INTERNET permission is declared;
the only merged permission is AndroidX's signature-protected receiver permission.

APK size: 10,875,494 bytes (about 10.4 MiB).
SHA-256: `38d9e26b10b2b02a499e201178e5762584d2b46cfd4e753408082ef6e9e782a2`.

Identical copies:
- `dist/ember-debug.apk`
- `/home/jowker/Downloads/Ember-0.1.0.apk`

This is a debug-signed personal testing build. Keep the current debug signing key
for in-place updates; use an exported backup before an uninstall or key change.

## Visual evidence and limits

Native Robolectric rendering ran at Android API 28 with compile API 35 resources.
Saved previews in `docs/screenshots/`: dashboard, 375dp small-screen dashboard,
landscape dashboard, 2x font-scale dashboard, task detail and leaderboard. All six
renders were generated successfully; the dashboard, small-screen, landscape,
large-text, task-detail and leaderboard output were inspected. Short windows and
large text use the dashboard's scrolling fallback; normal task pagination is
horizontal. Screenshots use test fixtures, not real personal history; a fresh
installation starts empty.

Measured text contrast: ivory/background 16.46:1, muted/surface 7.02:1,
orange/surface 6.51:1 and dark text/orange button 7.28:1.

No physical Infinix phone was connected, and no emulator was launched. Real-device
installation, keyboard interactions, touch gestures, TalkBack and OEM-specific
behavior remain unverified. Render tests do not replace those checks. The intended
first device is the user's Infinix Hot 50 Pro (reported software 14.5.0).

## Regression and review evidence

A focused JUnit run first passed the original 21 statistics/backup tests. Two new
incomplete-backup tests then failed as expected, demonstrating that empty or
partial JSON could be accepted. Requiring all four envelope fields made all 23
focused tests pass; the final Gradle suite also passed those tests.

Fresh source review identified and resolved incomplete-backup acceptance,
collapsed short-window layouts, and restored editor/note draft loss. Actual Room
checks verify duplicate-day uniqueness, undo, archive preservation, replacement
restore, invalid-restore preservation and persistence after database reopening.

No deployment, repository publication or live API connection was performed.
Existing `/home/jowker/AGENTS.md` was preserved. This new project's `AGENTS.md`
contains the project-specific contributor guide.
