# Ember 0.2 Focus Sessions and Reminders Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Deliver durable task-linked 50-minute focus sessions, bounded optional reminders and readable history without losing Ember 0.1 data.

**Architecture:** Room owns session/settings state; pure Kotlin functions derive remaining time and reminder eligibility. A single process-scoped store serializes UI and receiver commands; AlarmManager and native notification chronometers handle background deadlines without a continuously running service. Reconcile database state and OS scheduling after mutations, launch, reboot and permission/time changes.

**Tech Stack:** Existing Kotlin 2.1.20, Compose, Room 2.7.1, Java 17, SDK 26–35, JUnit4 and Robolectric. No new dependencies planned; migration proof uses a file-backed v1 fixture from the existing schema JSON.

**Spec:** `docs/superpowers/specs/2026-10-22-ember-v02-design.md`

**Research:** `docs/superpowers/research/2026-10-22-ember-v02-research.md`

## Global Constraints

- Default focus duration **50 minutes**; per-task range **1–180 minutes**.
- One active session; running and paused both occupy the single slot.
- Manual daily check-in; timer expiry never automatically awards a streak.
- Optional daily reminder plus one repeat **15 minutes after initial delivery**.
- English UI; existing ember palette, horizontal task board, min SDK 26 / target 35.
- Package `dev.toghrul.ember`; versionCode **2**, versionName **0.2.0**; same signing identity.
- Explicit Room v1→v2 migration; accept v1 and v2 backups; no destructive fallback.
- No network/account/API, overlay, full-screen alarm or DND-bypass permission.
- One worker for Gradle; no concurrent build/edit or persistent test servers.
- Existing project has no Git repository. Record checkpoints in progress.md; do not initialize Git or fabricate commits.
- This is a planning deliverable. Execute only after user's final scope/method choice.

## Review Focus

1. Rapid double-tap/old notification action: one active session, no duplicate check-in, no mutation of a newer session (Tasks 1, 3, 5).
2. Permission revoked after scheduling / Android 14 notification dismissal: saved session survives; downgrade delivery honestly (Tasks 4, 5).
3. Restore while an old alarm is pending: old task IDs/actions cannot restart or complete imported records (Tasks 3–5).
4. Clock/time-zone change, DST and midnight: duration remains monotonic in a boot; check-in uses confirmation day (Tasks 1, 3, 4).
5. Save failure/process recreation/large text: never claim unsaved text persisted; controls and saved history remain reachable (Tasks 6, 7, optional Q).

---

## File and interface map

Keep existing domain/data/ui organization. Do not restructure unrelated screens.

| File (relative to app/src/main/java/dev/toghrul/ember/) | Ownership |
| --- | --- |
| domain/SessionModels.kt (new) | Serializable Room session/settings records, statuses and clock reading |
| domain/SessionRules.kt (new) | Pure remaining-time and allowed transition rules |
| domain/ReminderRules.kt (new) | Local-time calculation, bounded repeat/suppression |
| data/Database.kt (modify) | DAO additions, explicit v2 schema/migration and transactional writes |
| data/EmberStore.kt (new) | Shared DB lifetime, command mutex, session/settings operations |
| data/Backup.kt (modify) | Versioned envelope, v1 defaults, v2 validation/normalization |
| data/EmberViewModel.kt (modify) | UI state/actions via shared store; no private second DB |
| reminders/AlarmScheduler.kt (new) | Earliest due alarm, exact/inexact scheduling and capability checks |
| reminders/EmberNotifications.kt (new) | Native channels, countdown, completion and reminder actions |
| reminders/EmberReceivers.kt (new) | Alarm/action/recovery receivers with bounded asynchronous work |
| ui/FocusScreen.kt (new) | Timer, pause/resume, finish review and compact timer strip |
| ui/TaskHistory.kt (new) | Daily notes and sessions, notes filter and expanded text |
| ui/TaskScreens.kt, ui/Settings.kt (modify) | Duration/reminder controls, history entry and capability UI |
| MainActivity.kt, ui/Dashboard.kt (modify) | Routing, saved board state, intent handling and timer entry |

Tests use matching `app/src/test/java/dev/toghrul/ember/{domain,data,reminders}/` paths.
Schema artifacts: retain `app/schemas/dev.toghrul.ember.data.EmberDatabase/1.json`; add `2.json`.

### Shared contracts decided here

`ClockReading(wallMs: Long, elapsedMs: Long, bootCount: Int)` uses elapsedRealtime
and Settings.Global.BOOT_COUNT (available at min SDK 26). All duration arithmetic
is Long milliseconds. No timing logic reads the real clock inside unit tests.

`SessionStatus`: RUNNING, PAUSED, FINISHED, CANCELLED, INTERRUPTED.
`SessionRecord` fields: id, taskId, status, durationMs, remainingMs, startedAtMs,
segmentElapsedMs (nullable), bootCount, deadlineWallMs (nullable), endedAtMs
(nullable), title (optional, max120), note (default empty), generation (UUID), activeSlot (nullable Int),
reviewed (false), alertClaimed (false). At a running segment's start remainingMs
is its budget; at pause it is the saved budget. Finished/cancelled records have
no activeSlot; only RUNNING/PAUSED use activeSlot=1, protected by a unique index.
Session FK references tasks, CASCADE on deletion (normal UI archives instead).

`TaskPreferencesRecord`: taskId (PK/FK), focusMinutes=50, reminderMinuteOfDay
(nullable Int), reminderEnabled=false, revision (UUID), nextReminderAtMs (nullable),
followUpAtMs (nullable), deliveryDate (nullable ISO local date), deliveredCount=0,
suppressedDate (nullable ISO local date). Starting/checking in/skipping marks that
date suppressed; a cancelled start does not undo it. Reset delivery state by date.

Pure API: `remainingMillis(session: SessionRecord, now: ClockReading): Long`
clamps 0..durationMs. Same-boot RUNNING uses elapsed delta; different-boot uses
wall deadline, clamps, then reanchors to the new boot. PAUSED uses saved budget.
`nextReminder(time: LocalTime, after: Instant, zone: ZoneId): Instant` returns a
strictly future occurrence, resolving DST with java.time. `followUpAt(deliveredAtMs:
Long): Long` adds 900_000. Preserve the original scheduled local day in event IDs.

`SessionCommand`: Start(taskId, minutes), Pause(id, generation), Resume(id,
generation), Cancel(id, generation), Expire(id, generation), SaveNote(id, text),
Review(id, completeToday). `CommandResult`: Applied, Ignored, Conflict(activeId).
Store API: `suspend dispatch(command: SessionCommand, now: ClockReading): CommandResult`,
`suspend savePreferences(taskId: String, minutes: Int, reminderMinute: Int?, enabled: Boolean)`,
`suspend skipToday(taskId: String)`, `suspend restore(snapshot: Snapshot)`.
Review marks reviewed transactionally; an already-reviewed session cannot earn
credit again tomorrow. A normal task check-in remains separately available.

`EmberStore.get(context)` owns one Room connection and Mutex per process. Its
internal test constructor accepts a database and `clock: () -> ClockReading`;
production uses the Android clock. Existing
saveTask/archive/check-in/backup operations also use this mutex. All DB mutation
and subsequent schedule reconciliation are serialized. Use Room transactions for
read/validate/write; do not run Android notification calls inside a transaction.
`EmberStore.reconcile(reason: ReconcileReason)` expires due sessions, updates
reminders and refreshes OS scheduling. Reasons: MUTATION, ALARM, LAUNCH, BOOT,
TIME_CHANGED, CAPABILITY_CHANGED. It obtains its own fresh ClockReading.
`AlarmScheduler.reconcile(nextDeadlineWallMs: Long?, now: ClockReading)` only
applies the next alarm chosen by store reconciliation; it never calls back into
the store or tries to acquire its mutex. Null cancels the existing alarm.
On crash recovery, DB rows are authoritative even when an OS alarm survived.

## Task 1: Prove timer and reminder rules

**Files:** Create domain/SessionModels.kt, SessionRules.kt, ReminderRules.kt;
create domain/SessionRulesTest.kt and ReminderRulesTest.kt.
**Consumes:** Existing TaskRecord/CompletionRecord and java.time.
**Produces:** Contracts above; DEFAULT_FOCUS_MINUTES=50.

- [ ] Write tests `defaultFocusIsFiftyMinutes`, `pauseExcludesElapsedTime`, `clockChangeWithinBootDoesNotChangeRemaining`, `rebootReanchorsFromWallDeadline`, `overdueNeverGoesNegative`, `repeatIsFifteenMinutesAfterDelivery`. Assertions: default=50, duration=3_000_000ms; 10 minutes elapsed leaves 2_400_000ms; any paused delay leaves same remainder; followUpAt(1000)=901000.
- [ ] Add `dstGapMovesToFirstValidLocalTime` (Europe/Berlin 2026-03-29, 02:30 → 03:00 local), `dstOverlapFiresOnce` (2026-10-25), `afterTodayTimeSelectsTomorrow`, and `suppressedOrCompletedTaskHasNoFollowup`. Include multiple tasks at one timestamp and duplicate event IDs.
- [ ] Run `./gradlew testDebugUnitTest --tests '*SessionRulesTest' --tests '*ReminderRulesTest' --no-daemon --max-workers=1`; expect unresolved production symbols or assertion failures, not an environment failure.
- [ ] Implement the records and pure rules. For DST gaps use the transition's first valid local time, not LocalDateTime.atZone's gap-shifting behavior; choose the earlier offset in overlaps and mark the day delivered once. Reject minutes outside 1..180 and malformed time values.
- [ ] Re-run the same tests; require PASS. Record checkpoint; no app behavior is wired yet.

## Task 2: Persist sessions/settings and preserve installed data

**Files:** Modify data/Database.kt; create data/EmberStore.kt and data/MigrationTest.kt;
modify app/build.gradle.kts to expose schemas as test assets; export schema2.json.
**Consumes:** Task 1 records.
**Produces:** DAO session/preferences flows, lookup/upsert methods and MIGRATION_1_2;
EmberStore.get(context), state flows, one shared mutex.

- [ ] Build a real v1 SQLite fixture from the checked-in schema, containing category, archived task, completion and saved note. Expose app/schemas as test assets; parse database.entities createSql and setupQueries from 1.json, substitute each table name, set SQLite user_version=1 and retain the recorded Room identity. Close raw SQLite before opening the same file through Room with MIGRATION_1_2. No new test dependency is required.
- [ ] Add `v1MigrationPreservesEveryOriginalColumn`, `reopenRetainsPausedAndRunningSession`, `uniqueSlotRejectsConcurrentActiveRows` and `archiveKeepsSessionHistory`. Assert old daily note unchanged; missing preferences resolve to 50 minutes/reminders off; rollback leaves previous rows intact.
- [ ] Run `./gradlew testDebugUnitTest --tests '*MigrationTest' --tests '*DatabaseTest' --no-daemon --max-workers=1`; verify red before adding the migration.
- [ ] Add the two new tables, FK/index definitions and migration; retain old tables unchanged. Register migration at the store's sole database builder. Do not use destructive fallback or recreate existing task rows.
- [ ] Re-run tests and inspect exported schema2.json against SQL/Room defaults. Keep Store's lifecycle application-scoped; ViewModel.onCleared must not close a DB used by a receiver.

## Task 3: Transactional commands, review and backup compatibility

**Files:** Implement data/EmberStore.kt; modify data/Backup.kt and data/Database.kt;
add data/SessionStoreTest.kt; extend data/BackupTest.kt.
**Consumes:** Task 2 DAO/store; Task 1 timing functions.
**Produces:** dispatch/savePreferences/skipToday/restore contracts; Snapshot v2.

- [ ] Add `doubleStartHasOneWinner`, `oldGenerationCannotPauseResumedTimer`, `duplicateExpiryFinishesOnce`, `cancelPreservesElapsedHistory`, `timerExpiryNeverChecksIn`, `reviewAcrossMidnightCreditsConfirmationDate`, `reviewTwiceCannotCreditTomorrow`, `existingDailyNoteIsNotOverwritten`. Pin exact status/activeSlot/reviewed and one completion row.
- [ ] Add backup cases: v1 envelope → empty sessions/settings defaults; v2 round trip; missing new v2 keys rejected; unsupported version rejected; orphan session, duplicate activeSlot, invalid duration/status, >2,000-character note rejected; invalid import leaves DB unchanged.
- [ ] Run `./gradlew testDebugUnitTest --tests '*SessionStoreTest' --tests '*BackupTest' --no-daemon --max-workers=1`; observe red, then implement command validation/transactions. Rotate timing generation on start/pause/resume/cancel/expire, not note edits. A command for an archived/missing task fails safely; never silently switch active tasks.
- [ ] Extend Snapshot(version=2, categories, tasks, completions, sessions, preferences). Keep MAX_BYTES=8*1024*1024 and existing original-record limits; cap sessions at 100,000 and preferences at task count. Add `suspend snapshot(now: ClockReading): Snapshot` for export. Materialize active remainingMs with remainingMillis, then clear segmentElapsedMs/deadlineWallMs and use bootCount=-1 in portable copies. Snapshot validation permits these portable active records; live writes require timing anchors. Import never resumes them. Reanchor same-device state only on live recovery.
- [ ] On valid restore normalize running/paused imports to INTERRUPTED history with elapsed work, clear activeSlot, rotate all generations/revisions, disable reminders while retaining selected times/durations, clear delivery tokens. Only replace data after full validation; reconcile alarms after transaction commit. A corrupt live v2 envelope cannot silently become empty data.
- [ ] Re-run tests, including `oldActionAfterRestoreIsIgnored` and `savedNoteSurvivesReopen`. For restore's OS-side crash window, receiver must re-read current generations and eligibility before applying effects.

## Task 4: Android alarms and recovery

**Files:** Create reminders/AlarmScheduler.kt and reminders/EmberReceivers.kt;
modify AndroidManifest.xml; add reminders/AlarmSchedulerTest.kt and RecoveryTest.kt.
**Consumes:** Shared store, nextReminder/remainingMillis and persisted tokens.
**Produces:** `AlarmScheduler.reconcile(nextDeadlineWallMs, now)` and store reconcile(reason); manifest receivers.

- [ ] Add tests `earliestEventSchedulesOneAlarm`, `simultaneousDueTasksAreProcessedTogether`, `deniedExactAccessUsesInexactAlarm`, `revocationRaceDoesNotCrash`, `bootSkipsMissedReminders`, `staleAlarmAfterSettingsChangeDoesNothing`, `timezoneChangeRebuildsDailyReminder`, `startingOrCompletingCancelsFollowup`. Use injected scheduling capability in pure tests plus Robolectric AlarmManager inspection where supported.
- [ ] Run `./gradlew testDebugUnitTest --tests '*AlarmSchedulerTest' --tests '*RecoveryTest' --no-daemon --max-workers=1`; prove red, then implement one explicit immutable broadcast PendingIntent for the earliest due event. Drain all currently due DB events before scheduling the next. Re-read eligibility at delivery, not merely scheduling.
- [ ] Declare POST_NOTIFICATIONS, SCHEDULE_EXACT_ALARM, RECEIVE_BOOT_COMPLETED and VIBRATE. Private alarm/action receivers; recovery receiver accepts only BOOT_COMPLETED, TIME_SET, TIMEZONE_CHANGED, MY_PACKAGE_REPLACED and exact-access-granted events. System broadcasts need manifest delivery; do not depend on a cached activity receiver.
- [ ] Use setExactAndAllowWhileIdle when permitted, otherwise setAndAllowWhileIdle; catch a permission-revocation SecurityException and downgrade. Re-check capabilities at every app resume. No repeating service, WakeLock or one-second background alarm.
- [ ] Process via goAsync and bounded coroutine IO, always finish PendingResult; no network/long-running job. Crash recovery on next launch/recovery signal reads DB as truth. Do not claim DB/notification atomicity: claim an alert before posting for at-most-once attempts, accepting possible missed alert after a process crash; saved finish/review remains visible.
- [ ] Builder policy: suppress missed daily reminders on BOOT/TIME_CHANGED/LAUNCH; ALARM may deliver a primary up to 60 minutes late, then schedule a single repeat 15 minutes after actual posting. Overdue >60-minute reminders are dropped. Overdue sessions always finish; boot/launch shows saved finish state without replaying sound. ALARM may alert up to 60 minutes late. Starting focus suppresses all due reminders during that active focus; do not replay them afterward.
- [ ] Add tests for those exact 60-minute boundaries, a system clock rollback during a running segment and repeated recovery events. Re-run focused tests. Android Doze rate limits still apply; no absolute timing guarantees for short back-to-back timers.
- [ ] Add `editingReminderDoesNotResetDailyLimit` and `undoCheckinDoesNotRestartSuppressedReminders`: retain same-day deliveredCount/suppression across edits, rotate revision and cancel old follow-ups; schedule a new future occurrence only if that day's eligibility remains. Coalesced primary/follow-up events never exceed two posts per task/day.

## Task 5: Native notifications, safe actions and permissions

**Files:** Create reminders/EmberNotifications.kt; extend EmberReceivers.kt;
modify MainActivity.kt/Settings.kt for consent/status; add reminders/NotificationTest.kt.
**Consumes:** Task 4 scheduling and Task 3 commands.
**Produces:** Timer, end and reminder channels, immutable actions and consent flow.

- [ ] Test `countdownUsesNativeChronometerAndTimeout`, `pausedTimerHasNoRunningChronometer`, `endAlertHasNoAutomaticCompletion`, `stalePauseActionIsIgnored`, `notificationDismissalDoesNotCancelSession`, `deniedPostingStillPersistsFinishedSession`. Check three channels: timer LOW/silent; reminders DEFAULT; session_end DEFAULT with vibration. No session note appears in notification text; use PRIVATE visibility.
- [ ] Run `./gradlew testDebugUnitTest --tests '*NotificationTest' --no-daemon --max-workers=1`; prove red. Implement countdown with setUsesChronometer(true), setChronometerCountDown(true), when=wallNow+remaining, timeoutAfter=remaining and setOnlyAlertOnce(true). Pause shows fixed remaining; expiry removes running notification. Do not promise a non-dismissible Android 14 notification or Android 16 status chip.
- [ ] Pause/Resume actions target private broadcast commands carrying session ID+generation. Reminder Start is an explicit Activity PendingIntent, carrying task ID+revision+scheduled day; validate before starting, and honor an existing active-session conflict. Open uses no mutation; Skip today only suppresses reminders. All PendingIntents immutable, separately identified; repeat taps/new intents do not restart a session.
- [ ] Ask POST_NOTIFICATIONS in context when first starting a notified session or enabling a reminder. Offer Alarms & reminders settings separately; opening settings is never treated as a grant. Denial leaves manual focus/check-in usable, with honest alert status and settings links. Respect DND/channel settings; do not request overlay/accessibility/full-screen privileges.
- [ ] Re-run tests. On supported API levels use notification permission/channel checks; use test adapters for policy branches when a newer Robolectric runtime is unavailable. Explicitly reserve real API34 posting/lock-screen validation for Task 8.

## Task 6: Focus UI and dashboard continuity

**Files:** Create ui/FocusScreen.kt; modify MainActivity.kt, ui/Dashboard.kt,
ui/TaskScreens.kt and data/EmberViewModel.kt; add FocusUiTest.kt and BoardStateTest.kt.
**Consumes:** Store flows/commands, notifications and preferences.
**Produces:** FocusScreen, FocusStrip, focus/review routes, persisted board navigation.

- [ ] Add tests for restored filter/page after focus/detail/tab navigation, explicit filter resetting to page0, page clamping after archive/import, no task reorder on check-in, duration default50/range validation, active-session conflict, review Close versus Complete today, and recreation retaining timer state. Use a deterministic fake store/clock for control assertions.
- [ ] Run focused UI/state tests red. Add a saveable board state holder above routes; remove unconditional page0 reset on composition restoration. Preserve scroll and category; wait for loaded data before invalidating restored selection.
- [ ] Extend EmberState with sessions/preferences; ViewModel delegates mutations to the shared store. Add Start focus to task detail and duration/reminder settings. Countdown updates while visible from clock-derived remaining; it is not the source of session time. At zero issue one generation-checked Expire. Don't announce every second to TalkBack.
- [ ] Add compact FocusStrip with task name/time and accessible open/pause action above the dashboard; dedicated scrollable FocusScreen has large stable-width timer, Pause/Resume, Cancel confirmation. Finished review offers session note Save, Complete today and Close. Preserve saved notes and disclose unsaved edits; failed saves keep text for retry. Archive active task confirms cancellation plus archive together.
- [ ] Handle onNewIntent as well as initial launch; a rejected/stale reminder intent opens safely without starting. Back returns to previous route; no detached overlay or navigation library required.
- [ ] Re-run focused tests; render 393×852dp, short window, landscape and 2× text. Ensure timer strip does not remove horizontal task access or shrink buttons below 48dp. Save previews under docs/screenshots/ with v02 names.

## Task 7: Readable permanent history

**Files:** Create ui/TaskHistory.kt; modify ui/TaskScreens.kt; add HistoryTest.kt.
**Consumes:** Daily completions and all session states from EmberState.
**Produces:** TaskHistory sheet and task detail history entry, including archives.

- [ ] Add tests `oldDailyNoteIsReadable`, `notesFilterHasDistinctEmptyState`, `dismissHistoryKeepsTodayDraft`, `longNoteExpands`, `cancelledSessionShowsActualElapsed`, `futureDailyDatesExcluded`. Preserve completion local date as recorded; session timestamps display local date/time with zone label and measured duration.
- [ ] Run `./gradlew testDebugUnitTest --tests '*HistoryTest' --no-daemon --max-workers=1`; observe red, then add a keyed lazy list, date/type labels, status, actual duration and expand/collapse. No historical daily check-in editing or backfill. Unreviewed finished sessions can reopen the same guarded review; reviewed history is read-only.
- [ ] Re-run tests; render empty, notes-only and 2,000-character entries at large text. Do not infer old focus minutes from streak history. Verify archive restores retain both history kinds.

## Optional Q: Saved quick note while focusing (recommended; not selected yet)

**Files:** ui/FocusScreen.kt, data/EmberStore.kt; FocusUiTest.kt, SessionStoreTest.kt.
**Interface:** Existing SaveNote(id, text); existing SessionRecord.note, max2,000.

- [ ] Test saving “Learned: gradient descent / Next: derive update rule” during RUNNING and PAUSED; close/reopen database and assert identical note. Assert a failed save never displays Saved, and old async results cannot overwrite newer draft text.
- [ ] Run focused tests red; expose the same session note editor during focus with explicit Save, Saving…, Saved and retry states. No autosave claim; unsaved text is visibly marked. Use optional Learned / Blocked / Next step placeholder, not mandatory fields.
- [ ] Re-run tests and verify saved quick note appears unchanged at finish/history. Navigating back with edits asks save/discard/stay; remain on screen until a requested save succeeds. No new table or backup field.

## Optional N: Delivery check (recommended; not selected yet)

**Files:** ui/Settings.kt, reminders/EmberNotifications.kt; NotificationTest.kt.
**Interface:** `sendTestEndAlert(): Boolean` uses real session_end channel with a distinct test notification ID, no session mutation.

- [ ] Add tests `testAlertUsesEndChannelWithoutCreatingSession` and `disabledChannelShowsSettingsAction`. Run focused tests red.
- [ ] Add concise status for notification permission, end/reminder channel availability, exact-alarm access and OS battery-restricted state (API guard). Test alert posts through the real end channel, labelled Test alert; state clearly that this tests posting, not screen-off delivery. No automatic battery exemption request.
- [ ] Re-run tests; phone instructions include a separate one-minute screen-off session followed by a normal 50-minute session. Do not present the short test as proof of long-term reliability.

## Optional B: Voluntary 10-minute break (only if selected)

**Files:** Extend Task1 SessionModels/Rules, Task2 migration, Task3 backup/store,
Task5 notifications, Task6 focus UI; extend corresponding tests.
**Interface delta:** `SessionKind { FOCUS, BREAK }`, SessionRecord.kind=FOCUS;
`SessionCommand.StartBreak(taskId: String)` creates 600_000ms BREAK in the same
unique active slot. Apply before exporting v2 schema, not a later v3 migration.

- [ ] Add tests `breakRequiresUserStart`, `breakLastsTenMinutes`, `breakUsesTheSingleActiveSlot`, `breakNeverCompletesTaskOrAddsFocusTime`, `pausedBreakSurvivesReboot`, `breakBackupRestoresAsInterrupted`, `breakDoesNotSuppressTaskReminderLikeFocus`. Default kind for old/new focus records is FOCUS.
- [ ] Run focused tests red. After finished focus review add Take a 10-minute break; it never changes check-in choice or auto-starts another focus. Break finish has no Complete today action; it offers Start focus for that task or Close. Preserve original focus history separately; exclude breaks from focus totals and quick learning note prompts.
- [ ] Apply all shared migration/backup/action/range validation to kind; break recovery uses the same clock/scheduler. Re-run affected tests. No ambient audio, long-break schedule or automatic repeated cycle.

## Task 8: Verify, review and deliver the update

**Files:** app/build.gradle.kts, ui/Settings.kt, README.md, docs/verification.md,
progress.md; screenshots; dist/ember-debug.apk and ~/Downloads/Ember-0.2.0.apk.
**Consumes:** Selected optional tasks plus all core deliverables.
**Produces:** Verified update artifact and exact test/device evidence.

- [ ] Freeze app edits; set versionCode2/name0.2.0 and visible version label. Keep Ember-0.1.0.apk untouched. Verify original signing certificate before assembling replacement; do not create a fresh debug key.
- [ ] Run sequentially: `./gradlew testDebugUnitTest --no-daemon --max-workers=1`, `./gradlew lintDebug --no-daemon --max-workers=1`, `./gradlew assembleDebug --no-daemon --max-workers=1`. Record exact pass/failure counts and lint warnings; broad reruns only after relevant fixes. Inspect generated previews visually.
- [ ] Review complete diff/file changes against the spec, especially migrations, stale actions and denied permissions. Use a fresh code reviewer at completion if the chosen execution approach includes it. No live-device success claim from Robolectric alone.
- [ ] Validate APK with build-tools35.0.0 apksigner/zipalign/aapt: package matches, version increments, certificate digest equals 0.1, ARM64 remains included. Copy to versioned Downloads path only after checks pass and record SHA256.
- [ ] On an authorized connected phone, use an in-place update (never uninstall) and inspect an existing task/note/streak; test screen-off expiry, pause/resume notification, another app open, repeated taps, denied permissions, app swipe-away, reboot recovery, time-zone change and backup/restore. Confirm phone OS/API using adb shell getprop when available. If no phone is connected, mark every device check unrun and provide concise manual instructions; do not install an emulator or download another SDK without need.
- [ ] Update README with permissions, approximate-delivery fallback, backup, update/install and Force stop limitations. Record user-selected optional IDs, no persistent processes, actual verification and remaining phone checks in progress.md/shared CONTEXT.md.

## Plan double-check and execution handoff

Before handoff verify: every spec requirement maps to a task; default50 occurs in
model, migration fallback and UI; no duplicate DB builders; lifecycle/receiver
commands share validation; partial imports cannot wipe data; optional B changes
all backup/schema/history consumers; optional features remain unselected until
user choice. Re-read signatures and exact constants for consistency.

Recommended scope: core + Q + N, with B optional. Recommended execution: Native
(inline), because store, migration, alarms and UI share tightly coupled contracts;
one final independent review catches cross-cutting mistakes. Subagent-driven is
available if user wants independent review of each task at higher context cost.
User requested a final scope/method question. Wait for that answer before running
implementation skills or touching production code. This plan is not test evidence.

### Completed planning review — 2026-10-22

This review verifies the plan, not an implementation. No app tests/build ran for
0.2 because production code is unchanged.

| Spec requirement | Owning tasks |
| --- | --- |
| Free-start 50-minute sessions, pause/resume/cancel, one active timer | 1, 2, 3, 6 |
| Native outside-app countdown, safe actions, end alert | 4, 5, 6 |
| Explicit daily check-in, midnight, no duplicate credit | 1, 3, 6 |
| Optional local daily reminders, bounded repeat, suppress/skip | 1, 3, 4, 5, 6 |
| Reboot/process death/clock and permission changes | 1, 2, 4, 5 |
| Permanent notes/history and preserved dashboard | 2, 3, 6, 7 |
| v1 migration, v1/v2 backup, stale work after restore | 2, 3, 4, 8 |
| Accessibility, screenshots, signing and installed update | 6, 7, 8 |
| Proposed additions remain separate choices | Q, N, B |

Self-review fixes: made scheduler's direction explicit to avoid recursive mutex
acquisition; selected a concrete v1 file fixture with the actual schema identity;
made portable active-session export normalization explicit; retained reminder
limits across same-day edits/undo; aligned focus-time reminder suppression across
spec/plan; documented native countdown expiry and Android 14 dismissal.

Read-only local check confirmed v1 schema has categories/tasks/completions and
setup queries, identity 3f42c61fef1ae79d2905e5b67cfd4ba5. Document assertions passed:
8 core tasks, 3 optional tasks, 54 unchecked implementation steps, default50,
migration/restore cases and balanced fenced blocks. All main source paths were
checked against the repository; created paths are explicitly labelled. Technical
premises were checked against official Android sources in the research record.
X access was attempted but blocked; no X content is claimed verified.

## Execution authorization

User selected core + Q + N + B and Native execution with final independent review.
Q includes an optional session topic title (max120) plus note in each task Notebook.
Include title in schema2, v2 backup validation and session/editor/history tests.

## Execution result — 2026-10-22

Core Tasks 1–8 and selected Q/N/B are complete. Exact execution evidence and
rulings are in `.superpowers/ember-v02/progress.md`; public verification and
artifact details are in `docs/verification-v02.md`. Original step checkboxes
are retained as the planning record rather than retroactively marking every
named illustrative test as implemented. Store/domain/native-render checks were
used as documented; no physical phone was attached. Final: 71 tests pass,
lint0 errors/4 style warnings, APK builds, signing identity and alignment match.
The original 0.1 APK remains unchanged; 0.2 is delivered as a separate APK.
