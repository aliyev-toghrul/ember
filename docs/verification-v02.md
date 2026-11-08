# Ember 0.2 verification

## Implemented scope

Native offline focus sessions (default 50 minutes, task-specific 1–180), optional
10-minute breaks, durable task-owned Notebook entries with optional title/body,
bounded daily reminders, native countdown/actions, delivery status/test alert,
past daily notes and dashboard continuity. Manual daily streak rules preserved.

## Automated evidence

`./gradlew testDebugUnitTest --offline --no-daemon --max-workers=1`:
**71 tests, 0 failures, 0 errors** (final-tests2.log, BUILD SUCCESSFUL).
Includes real file-backed Room v1→v2 migration and reopening saved Notebook/timer,
monotonic/pause/reboot time, manual/midnight credit, serial starts and stale tokens,
v1/v2 backup and normalized import, reminder recovery/repeat limits, notification
payloads, repeated failure callbacks, one-time intent consumption and native UI
rendering. This is JVM/Robolectric evidence, not physical phone execution.

`./gradlew lintDebug --offline --no-daemon --max-workers=1`:
**0 errors, 4 warnings**, BUILD SUCCESSFUL (final-lint.log). All four warnings
are UseKtx suggestions to prefer String.toUri over Uri.parse; no dependency
updates or behavior change was introduced for those style suggestions.

`./gradlew assembleDebug --offline --no-daemon --max-workers=1`:
**BUILD SUCCESSFUL** (final-build.log).

Delivered `/home/jowker/Downloads/Ember-0.2.0.apk` (11,038,023 bytes), also `dist/ember-debug.apk`.
Package `dev.toghrul.ember`, version `0.2.0` / code `2`,
min SDK `26`, target `35`, ARM64 included; no INTERNET permission.
`apksigner verify --verbose --print-certs` passed and matches the 0.1 certificate.
`zipalign -c -P 16 4` passed. Original 0.1 APK hash remains unchanged.

APK SHA-256: `ec2e8020ea1b6726e916b4f1e93641134ad4e2898dd0720f2ae1a2800e8ab44c`.
Signer SHA-256: `05b7ed4e8ae0b02b6d0821253464671de3ba77af3c445d362fad1aae89f7d738`.

## Independent review and fixes

One fresh reviewer inspected the complete change against spec/source. Five
Important findings were accepted and fixed; no Critical or Minor findings raised:

| Finding | Resolution / evidence |
| --- | --- |
| Expiry replaced an unsaved Notebook draft | Stable session-based saveable key, retained route ID; focusRouteKey regression and full suite |
| Recreation replayed notification navigation | All route extras consumed once; two LaunchIntentTest cases |
| Midnight repeat consumed tomorrow's allowance | Original-day eligibility, a repeat never schedules a repeat; RecoveryTest regression |
| Identical save errors could lock editor | Explicit success/failure callback per request; SessionFailureTest repeats same error twice |
| Short historical note could truncate at large fonts | Every nonblank daily note offers Read full note; no character-count gate |

The callback test initially timed out on cold Room initialization with a 2-second
budget. It now opens the actual DB before timing and uses a bounded 10-second
request timeout; production failure handling remains exercised. A failed targeted
Gradle process ended143 once; retry completed normally. No unreported red checks.

## Visual evidence

Native Robolectric previews inspected:
- screenshots/v02-focus.png
- screenshots/v02-focus-small.png
- screenshots/v02-focus-large-text.png
- screenshots/v02-notebook.png

Existing dashboard, landscape and large-text previews remain for comparison.
Long content scrolls; titles and session notes are optional; no production demo
records, network integration or new production libraries were introduced.

## Physical checks not run

`adb devices -l` returned no connected device. The temporary adb server was
stopped afterward. Actual Infinix screen-off delivery, DND/silent vibration/sound,
Android14 permission revocation, lock-screen actions, swipe-away, reboot, touch,
keyboard and TalkBack checks remain unrun.

On the phone: export a backup, install 0.2 over 0.1 without uninstalling, verify an
old task/note/streak, allow notifications and precise alerts through Ember
Settings, send a test alert, then try a 1-minute screen-off session and an ordinary
50-minute session. Confirm expiry asks for completion; test pause/resume and the
voluntary break. A test notification alone does not prove background reliability.

## Operational decisions

- Existing project is non-Git. Worked in place with a source baseline archive and
  durable ledger; no Git initialization, commit, publication or merge.
- Optional session topic title max 120 and note max 2,000, both persisted in task
  Notebook. A future larger limit requires adjusting validation, not data deletion.
- Schema/store/backup were verified as one coordinated data slice to preserve
  cross-component contracts. Equivalent store/domain/render checks replaced
  introducing a new heavy interactive UI-test dependency.
- Reminders/repeats expire at their originating local midnight; a 23:55 primary
  does not emit a 00:10 repeat or use tomorrow's allowance. Tradeoff: that late
  primary has no repeat, preserving tomorrow's chosen time.
- Physical/OEM evidence is explicitly unavailable; no simulator claim substitutes
  for it. Four UseKtx suggestions remain as style-only warnings.
- Kept build/test concurrency at one. Gradle's single-use process sometimes
  warned about the 384 MB metaspace budget; completed gates are reported below.
