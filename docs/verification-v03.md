# Ember 0.3.0 verification

## Delivered behavior

The user selected only the optional next-step feature from the research report.
Each task has at most one current next step (300 characters), edited from task
details or the current/unreviewed focus screen. Finished focus sessions retain
the controls until review. Archived tasks are read-only; breaks and reviewed
historical sessions do not offer editable next-step controls.

Replacing, clearing or completing a step retains history under Notebook → All
activity. Identical saves do not add revisions. These operations neither check
in a task nor finish a timer nor rewrite session/daily notes. No additional
libraries, services, network access, AI or other proposed features were added.

## Fresh test evidence

```bash
./gradlew testDebugUnitTest --offline --no-daemon --max-workers=1
```

**91 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESSFUL** in 1m34s.
Counted from the final TEST-*.xml files, copied to the workdir's full-results/.
The test task executed; it was not UP-TO-DATE. Prior 77 tests remain, with eight
store cases, five backup cases and one additional migration case. The existing
single native UI fixture now also exercises the next-step interaction flow.

| Contract | Evidence |
| --- | --- |
| Independent task steps; trim and duplicate-save behavior | NextStepStoreTest |
| Replace, clear, done; old revisions and daily note retained | NextStepStoreTest |
| Reject stale edits/done, including restored same-ID changed content | NextStepStoreTest |
| Archived task read-only; unarchive retains current step | NextStepStoreTest |
| Concurrent initial writers create only one current step | NextStepStoreTest |
| File-backed close/reopen and backup/restore retain current/done history | NextStepStoreTest |
| Invalid imports leave existing records intact | NextStepStoreTest and existing backup tests |
| v3 explicit envelope and full round-trip; literal v1/v2 import | NextStepBackupTest |
| Reject incomplete v3, duplicate/current/orphan/length/state/timestamp errors | NextStepBackupTest |
| v1→3 and v2→3 preserve prior records | MigrationTest, real SQLite fixtures |
| Add/edit/save/cancel, focus integration, done and history | NavigationScenarios within UiRenderTest |
| Existing streak/date, reminder, session, notification and error callbacks | Full 91-test suite |

Native interactions invoke actual Compose semantics on Robolectric API28. The
flow creates a step, cancels an edit, starts focus, marks only the step done,
sets another step, edits after session completion and opens retained history.
It asserts that the task has no completion credit. Session completion in this
specific scenario is a controlled database fixture; existing timer tests remain.

## Storage and compatibility

Room schema 3 adds only next_steps and its indices; schema1.json and schema2.json
remain unchanged. A task FK and unique (taskId, activeSlot) constrain current
steps. Store mutations run under the existing mutex/transaction and compare the
full expected current record. Closed text revisions remain immutable; activeSlot
determines the current step even if the clock moves backward.

New exports use backup v3; imports accept v1, v2 and v3. A v3 file must explicitly
contain nextSteps. All references, IDs and state invariants are validated before
replacement. Existing imported-session interruption and reminder-disable rules
remain. Older APKs cannot open schema3 or read v3 backups: export and retain a
pre-update backup before upgrading. No uninstall or downgrade was performed.

## UI inspection and review

Inspected native renders in app/build/screenshots/: v03-next-step-detail.png,
v03-next-step-editor.png, v03-next-step-finished.png and v03-next-step-history.png.
Also inspected the shared card at 750×1334, 1704×786 and 2× font scale. Text wraps
and controls remain readable in those images. Dialog text scrolls and uses IME
padding; physical keyboard/input, touchscreen and TalkBack have not been tested.

Independent read-only final review found no actionable issues in the production
changes, schema/migration, backup handling or tests. The reviewer did not run
builds/tests; fresh verification and delivery remain the main agent's evidence.

## Build and delivery

```bash
./gradlew lintDebug --offline --no-daemon --max-workers=1
./gradlew assembleDebug --offline --no-daemon --max-workers=1
```

Lint: **BUILD SUCCESSFUL** in 3m2s, **0 errors, 4 existing UseKtx warnings**.
APK build: **BUILD SUCCESSFUL** in 1m4s. Version 0.3.0/code4, package
`dev.toghrul.ember`, min26/target35, ARM64 included, no INTERNET permission.

`apksigner verify --verbose --print-certs` passed; signer matches delivered 0.2.1.
`zipalign -c -P 16 4` passed. Verified all three APK copies have the same hash:

- `/home/jowker/Downloads/Ember-0.3.0.apk`
- `dist/ember-debug.apk`
- `app/build/outputs/apk/debug/app-debug.apk`

Size: 11,070,791 bytes. SHA-256:
`c701d92f7963a4b90fcab8eff1423199cc13af06aa74d7b641aead41e3224aee`.
Signer SHA-256:
`05b7ed4e8ae0b02b6d0821253464671de3ba77af3c445d362fad1aae89f7d738`.

The prior delivered 0.2.1 APK and schema1/schema2 files were checked unchanged.
See delivery.json, signature.log, alignment.log and manifest.log in the workdir.
Install over the existing app; export a backup first and do not uninstall.

## Ledger and limits

Workdir: .tooling/next-step-2026-10-28/. Non-Git source baseline is preserved in
source-before.tar.gz; no repository was initialized.

- red-envelope.log: export version expected3/actual2 before data implementation.
- data-green.log: 32 targeted storage/backup/migration tests passed.
- red-ui.log: native task detail lacked Add next step at the intended assertion.
- The first wired UI run assumed offscreen LazyColumn history was already
  composed. Explicit ScrollToIndex semantics fixed the test's viewport assumption;
  production code was not changed to accommodate the harness.
- ui-green.log: native interactions and screen renders passed in 1m49s.
- full-tests.log and full-results/: fresh 91-test final suite.
- review.md and changes.diff: independent review record and implementation diff.
- lint.log/lint-results.xml, build.log and delivery.json: final release evidence.
- devices.log: adb found no attached device. The temporary server was stopped.
- resources-final.log: final RAM/process audit; no broad cleanup was performed.

Retrospective: the existing migration, transaction and explicit-callback patterns
were sufficient. Record identity alone is insufficient for stale-edit detection
when restore can retain an ID with different content; compare the full expected
record. Dialog semantics belong to a separate window; lazy history assertions
must scroll to the intended entry. No new skill/package was needed.

Physical installation, screen-off/OEM battery behavior, reboot, rotation/process
death with the dialog open, keyboard interaction and TalkBack remain unrun. The
feature's benefit for starting work is a user evaluation question, not an outcome
proved by these software tests.
