# Ember streak reset and correctness audit

> Execute inline using systematic-debugging, test-driven-development and verification-before-completion. Request one final independent review. User authorized implementation and debugging; no feature/design approval handoff is needed.

**Goal:** Correct per-task day rollover and fix demonstrated correctness defects, then deliver an installable update.

**Architecture:** Preserve completion history and derive each task's streak from its own local completion dates. Repair stale date propagation at the ViewModel boundary rather than adding destructive reset writes. Audit persistence, timers, reminders and UI ownership for concrete faults.

**Tech stack:** Kotlin, Compose, Room v2, JUnit4/Robolectric, Java17, Gradle8.12.1.

**Spec:** Existing `docs/superpowers/specs/2026-10-21-ember-design.md` daily rules and `2026-10-22-ember-v02-design.md`, plus user's bug report in this session.

## Constraints and decisions

- No new product features, libraries or schema changes unless a demonstrated fault requires them.
- Each task is independent; yesterday's streak remains active during today's opportunity, a fully missed local day breaks it. Best/history remain.
- Source is not a Git repository. Work in place; source baseline is `.tooling/streak-audit-2026-10-27/source-before.tar.gz`. No Git initialization/commit required.
- One Gradle build/test process at a time, `--offline --no-daemon --max-workers=1`.
- Preserve signing certificate and all existing user data for an in-place APK update.

## Review focus

1. One missed task while another continues: zero only the missed task.
2. Date changes without a task mutation or Activity recreation: observable state must refresh.
3. Backward/forward clock and timezone changes: use local dates, preserve stored history.
4. Midnight edits: never credit/delete the wrong displayed day or lose notes through stale UI state.
5. Reminder/session recovery and backup restore: no duplicate credits or lost saved history.

## Task 1: Date and streak regression

Files: `data/EmberViewModel.kt`, `domain/Statistics.kt` only if proven wrong; tests `domain/StatisticsTest.kt`, `data/DateRolloverTest.kt`.

- [x] Run existing baseline command (Gradle reports cached UP-TO-DATE; fresh full execution still required).
- [x] Add literal per-task multi-day missed/completed/undo/year boundary cases (13 statistics tests passed).
- [x] Reproduce stale ViewModel state after local date/timezone changes without task mutation; watch the regression fail.
- [x] Repair date propagation in the ViewModel, with lifecycle cleanup; preserve pure streak semantics.
- [x] Run targeted date/statistics/persistence regressions and confirm passed (API28 + API35 for date events).

## Task 2: Correctness audit

Files depend on demonstrated root cause; every added fix must have a regression that failed before it.

- [x] Review persisted completions/undo, note saves, concurrent mutation, sessions, reminders and backups.
- [x] Record concrete defects and reproduce them before fixing; retain speculative issues as hypotheses.
- [x] Request independent audit and final change review; resolve important findings (final review: no actionable findings).
- [x] Run full suite and Android lint (77 passed, 0 skipped; lint 0 errors, 4 existing style warnings).

## Task 3: Deliver update

Files: `app/build.gradle.kts`, `ui/Settings.kt`, `README.md`, `docs/verification-v021.md`.

- [x] Increment to version 0.2.1 / code3 and update visible version.
- [x] Build APK; compare certificate to delivered 0.2.0; verify signature, zip alignment and manifest.
- [x] Stage `~/Downloads/Ember-0.2.1.apk`, leaving old delivered APKs intact.
- [x] Document exact checks/results, audit findings, and physical-device limits; update shared context.

## Evidence ledger

- Initial inspection: pure `statistics()` already filters by taskId and computes current run from today/yesterday. No shared all-tasks reset branch exists.
- Initial hypothesis: ViewModel schedules a long delay until previously calculated midnight; date/timezone broadcasts reconcile reminders but do not refresh ViewModel's day. Await reproduction before changing.
- Optional clarification requested: user's concrete missed dates/count and behavior after reopening. Continue independent checks while awaiting answer.
- User clarified: after 3–4 days completed, skip one task for a whole day; following morning the omitted task appears unchanged, possibly even after reopening. Display location uncertain (possibly everywhere).
- `date-red.log`: 14 tests, 1 expected failure: visible date remained 2026-10-26 instead of 2026-10-27; 13 statistics tests passed.
- `navigation-red.log`: test harness compile error from protected `onNewIntent`; corrected to ActivityController.newIntent (no product change for this).
- `navigation-red2.log`: native receiver setup via ContextCompat failed in Robolectric API28 because its signature permission was not emulated as granted, despite merged manifest declaring it. Use native version-gated registration for these protected system broadcasts, avoiding that compatibility requirement.
- Independent audit traced every statistic consumer and disassembled both delivered APKs: taskId filtering and today/yesterday algorithm match source. No global all-tasks-reset branch. Persistent incorrect values after confirmed foreground reopening with correct clock remain unproven; do not claim the receiver fix explains that exact device history.
- Independent audit found new-form saved state reuse and detail-to-detail notification Back self-loop. Daily-note cross-date saved-state restoration is awaiting a behavioral regression.
- `navigation-red4.log`: native date events passed API28 and API35; note saver passed including same-day unsaved draft preservation. Multi-method native tests retained obsolete Robolectric/Compose scheduling state between tests; consolidated interactions into the existing single native UiRenderTest fixture, no new test dependencies.
- `ui-red.log`: native fixture produced the two intended regression failures: new form retained "First commitment"; Back remained on Coding details after a second notification. Note scenario passed. Both owning production fixes now applied.
- Added an end-to-end native card/detail scenario: missed task 04→00, continuing task 05, best=4. Full suite pending.
- Final independent review of changes.diff found no actionable issues. Device-specific reported history and certificate continuity explicitly remain separate verification items.
- Final: 77 tests passed; lint 0 errors/4 pre-existing UseKtx suggestions; assemble succeeded; package/code/version/signature/zipalign and date-receiver DEX verified. Certificate matches 0.2.0. Delivered Downloads/Ember-0.2.1.apk. No connected physical device; exact reported post-reopen history remains unconfirmed. See docs/verification-v021.md for final checksums and limits.
