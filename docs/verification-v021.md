# Ember 0.2.1 verification

## Scope and evidence

User report: after completing several tasks for 3–4 days, omitting one for a full
day appeared not to reset its streak the next morning. Reopening and display
location were uncertain. Audit covers date propagation, individual streaks,
Room persistence, undo, daily notes, navigation, sessions, reminders and backups.

The delivered 0.1 and 0.2 APKs were disassembled with the existing SDK dexdump;
both contain the same task-ID-filtered today/yesterday streak calculation as
source. No all-tasks reset condition was found. A fresh foreground resume already
refreshes the date. The user's exact persistent-on-reopen history is therefore
not reproduced without the device data; do not equate it with the demonstrated
date broadcast issue below.

| Check | Evidence |
| --- | --- |
| Independent 4-day task streaks; skip only A, keep B | 13 StatisticsTest cases passed; A=0, best=4; B=5 |
| Reopen actual Room file after missing only A; resume/duplicate/undo A | StreakPersistenceTest passed in navigation-red3.log |
| Visible date after timezone change, without check-in | date-red.log failed: expected 2026-10-27, actual 2026-10-26; native date receiver passed API28 in navigation-red3.log |
| Restore yesterday's detail editor on a new day | navigation-red3.log reproduced yesterday's text in today's field; validated saver passes, preserves same-day draft |
| New task form after successful creation | ui-red.log reproduced previous task name; successful editor state clearing passes |
| Notification from one task detail to another, then Back | ui-red.log reproduced detail self-loop; destination guard passes |
| Actual task cards/detail across a local date change | Native UI scenario passes: missed card 04→00, other card 05; detail current 00 and best 4 |

Fresh full suite:

```bash
./gradlew testDebugUnitTest --offline --no-daemon --max-workers=1
```

**77 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESSFUL** in 2m42s.
Results counted from all final `app/build/test-results/testDebugUnitTest/TEST-*.xml`.
Includes 13 statistics cases, two date-event cases (Android API28 and API35),
real file-backed Room reopen/duplicate/undo, all prior migration/backup/session/
reminder/intent/error-callback tests and one native UI fixture with four added
interaction scenarios plus existing size/font/screen renders. Native interactions
invoke real Compose semantics actions; they do not prove touchscreen input or
physical Android broadcast delivery.

Independent final review inspected changes.diff and the original source archive:
no actionable findings. Room stays at schema v2; no completion history is cleared
to reset a streak, no product features/libraries were added. Version is 0.2.1/code3.

```bash
./gradlew lintDebug --offline --no-daemon --max-workers=1
```

**BUILD SUCCESSFUL** in 2m12s. Lint XML: **0 errors, 4 warnings**, all existing
UseKtx URI style suggestions. No new lint errors/warnings.

```bash
./gradlew assembleDebug --offline --no-daemon --max-workers=1
```

**BUILD SUCCESSFUL** in 43s. Delivered
`/home/jowker/Downloads/Ember-0.2.1.apk`, also `dist/ember-debug.apk`;
11,038,023 bytes, package `dev.toghrul.ember`, version 0.2.1/code3, min26/target35,
ARM64 included, no INTERNET permission. APK DEX contains the new date receiver;
the prior delivered 0.2.0 DEX does not. Source schema and prior delivered APKs
remain intact.

`apksigner verify --verbose --print-certs` passed. Certificate matches delivered
0.2.0; `zipalign -c -P 16 4` passed. Copies have identical SHA-256:

`c64b407b87975dd01a0eadf90451d0509508e5aae887d3a2d25149dcf5c3ce26`

Signer SHA-256:
`05b7ed4e8ae0b02b6d0821253464671de3ba77af3c445d362fad1aae89f7d738`.
See delivery.json, signature.log and manifest.log in the verification workdir.
Install over the existing app without uninstalling. Export a backup first.

Date changes are observed by a ViewModel-owned application receiver for
DATE_CHANGED, TIME_SET and TIMEZONE_CHANGED, removed in onCleared. The existing
midnight timer and foreground refresh remain. Native registration uses
RECEIVER_NOT_EXPORTED on API33+, with the legacy registration below API33.
See [Android Intent system actions](https://developer.android.com/reference/android/content/Intent)
and [broadcast lifecycle](https://developer.android.com/develop/background-work/background-tasks/broadcasts).

## Verification ledger

Work directory: `.tooling/streak-audit-2026-10-27/`; source-before.tar.gz preserves
the original source/config/docs. This is an existing non-Git project.

- baseline.log: existing test command succeeded with cached UP-TO-DATE tasks;
  this is not counted as fresh execution of all 71 prior tests.
- date-red.log: 14 tests, one expected date regression; statistics cases passed.
- navigation-red.log: test-harness compile error (protected onNewIntent), corrected
  to ActivityController.newIntent; no product fix made for that harness error.
- navigation-red2.log: Robolectric did not emulate automatic grant of AndroidX
  Core's signature receiver permission; switched to native version-gated APIs.
- navigation-red3.log: 18 tests, date/statistics/persistence passed; note regression
  reproduced. Two UI tests failed before their target assertion; these harness
  failures are not counted as reproduced product failures.
- navigation-red4.log: date events passed API28 and API35, note saver passed;
  only the first native fixture updated consistently across separate methods.
  Consolidated interactions into the existing
  single native UiRenderTest activity (NavigationScenarios), avoiding new test
  dependencies and fixture-order failures.
- ui-red.log: new form retained "First commitment" and Back stayed on Coding
  details, both at their intended assertions; date-note scenario passed.
- full-tests.log: final fresh 77-test suite passed. Gradle warned that its
  single-use daemon would expire after the build at the existing 384MB metaspace
  limit, but completed successfully. No memory tuning was changed.
- lint.log: 0 errors, four existing UseKtx suggestions; build.log: successful APK.
- Final resource audit: no lingering build/test processes; temporary adb stopped.

`adb devices -l` returned no attached device. The adb server started for that
check was stopped. Physical Infinix foreground/background rollover, clock/timezone
changes, screen-off delivery, input/touch, DND, reboot and installation checks
remain unrun. Automated evidence will be reported separately.
