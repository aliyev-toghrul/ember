# EMBER 0.2 — Focus Sessions, Reminders and Lasting History

Status: core + Q + N + B approved; user chose inline execution and final independent review.
This supersedes the earlier History/Insights proposal. No 0.2 product code changed.

## Intent and confirmed choices

Preserve Ember's dark/fire identity and horizontal task dashboard. Help the user
start focused work, see remaining time outside the app, and remember to return.
Keep the existing native Kotlin/Compose/Room stack, English UI, offline operation,
package and signing key. Target phone: Infinix HOT 50 Pro, Android 14 family.

The user selected:
- Start sessions freely, without a compulsory working schedule.
- Optional reminder time per task, independent of session start.
- At reminder time notify once; if not started, repeat once after 15 minutes.
- At session end notify with sound/vibration; require explicit completion before
  changing the daily streak. Existing once-per-local-day streak rules remain.
- Tasks, notes and necessary session data must persist across ordinary app closes.
- Default focus duration is 50 minutes (explicitly changed by the user).

## Proposed product behavior — builder recommendations

### Focus sessions

One globally active session avoids conflicting countdowns. Each task remembers
its preferred duration, default 50 minutes; allow 1–180 minutes. Starting another
task while one is active offers to return to it or explicitly cancel it first.
Controls: Start, Pause, Resume and Cancel. Cancel requires confirmation in app;
never silently check in an interrupted session. Multiple finished sessions per
task/day are permitted but never multiply daily streak credit.

Show a compact timer above dashboard content and a dedicated focus view reached
from it. Keep task name, remaining minutes/seconds and pause/resume accessible.
Use the existing ember tokens and restrained flame treatment; no flashing.
Also show an Android ongoing countdown notification with pause/resume and open
actions. This is notification-shade/lock-screen content, not a promise of digits
inside the narrow system status bar or a floating overlay.

At zero stop timing, store the finished session once, and show a finished alert
plus an in-app review with optional note and Complete task / Close actions.
Close preserves the session without completing the task; the normal task check-in
remains available later. Complete uses the local date at confirmation, including
when a session crossed midnight; explain Today in the action. If already checked
in, do not duplicate it or overwrite a saved daily note silently. A session note
belongs to its session, separate from the existing daily check-in note.

Pause stores remaining duration; time paused is excluded. Timing derives from a
persisted deadline, not coroutine tick counts. Ordinary process death, navigation
and screen lock must not reset the timer. Recover after reboot using persisted
wall-clock timing; after reboot manual clock changes cannot be perfectly inferred.
Use monotonic timing during the same boot so wall-clock changes do not change
focus duration. Recover overdue sessions once without replaying stale alarms.

### Optional reminders

Per-task enabled switch and local daily time; disabled by default. No weekday
scheduler or required work window in this release. Send a useful task-named
notification with Start session and Skip today actions. Start opens the app and
starts/reveals the session safely; task detail also exposes these controls.

Send at most two reminders per task/local day: the selected time and one follow-up
15 minutes after actual initial delivery if still eligible. This avoids two
notifications arriving together when Android delays the initial alarm.
Starting that task, checking it in, skipping
today, archiving it, disabling reminders or changing its time cancels stale
follow-ups. A started-and-cancelled session does not restart today's reminders.
An active focus session suppresses other task reminders and follow-ups to avoid
interrupting focus; suppressed alerts are not replayed afterward. Skip today does
not change streaks. Reminder edits or undoing a check-in cannot reset today's
two-notification limit or restart a suppressed follow-up. Reminders already passed when enabled
start tomorrow. Reboot/time-zone changes reschedule future reminders without
backfilling missed notifications; DST gaps use the first valid local time and
ambiguous times fire once. No reminders for archived or already-completed tasks.

Ask notification permission when enabling this feature. Explain denied permission
and provide settings access without blocking manual sessions/check-ins. Separate
quiet running-timer and audible reminder/session-end channels, respecting device
DND and user channel choices. Sound/vibration cannot override those choices.

Use AlarmManager and system chronometer notifications rather than an always-on
per-second background loop. Request Alarms & reminders access for precise session
end/reminders on Android 12+. If denied, show approximate delivery explicitly;
foreground countdown still ends on time. On Android 14 new installs commonly
need this special access. Do not misuse unrelated foreground service types.
Expire the running countdown notification at its deadline; a delayed receiver
must not leave a negative countdown visible indefinitely. Android 14 users can
dismiss an ongoing notification; dismissing it never cancels the saved session.
Ordinary app closing is supported; Android Force stop blocks background delivery
until reopened. Phone/OEM battery restrictions require actual-device verification.

### Permanent history and continuity

Keep tasks, check-ins, daily notes, session notes/history, preferred durations and
reminder settings in Room. Add task history exposing past daily notes and sessions,
newest first, including archived tasks. Notes-only filtering and long-note expansion
must preserve today's unsaved draft. No historical check-in editing/backfilling.
Show actual session durations excluding pauses, not guessed focus time for old data.

Preserve dashboard category/page on returning from focus/detail and tab changes;
clamp invalid pages after archive/import. Keep task card order stable on check-in.
No new Insights tab or focus leaderboard in this release; session history provides
honest data for a later improvement.

## Data and compatibility

Upgrade Room v1 to v2 using explicit, tested migrations preserving all v1 records.
No destructive migration fallback. Store session state and reminder-delivery tokens
transactionally; duplicate/stale broadcasts must be harmless. Builder owns table
layout, IDs and synchronization details; history and active session state must be
unambiguous after crashes. Archive cancels any active session for that task with
confirmation and keeps history.

Backup v2 includes new durable settings and history; continue accepting v1 backups
with reminders disabled and empty session history by default. Restore validates
before replacement and atomically replaces data. Cancel/reconcile old scheduled
work only after a successful import; imported sessions never resume or emit alerts
automatically and imported reminders require explicit re-enabling on this device.
Preserve elapsed work for an imported active session as interrupted history.
Keep existing size/validation limits; reject unsupported newer formats clearly.

Deliver versionCode 2/versionName 0.2.0 signed with the original key. Preserve
Ember 0.1 APK and provide ~/Downloads/Ember-0.2.0.apk as an in-place update.
Uninstall/clear storage still deletes local records; JSON backups protect against
that loss. Do not imply cloud persistence. No network permission/API/account.

## Evidence and validation

Product references (inspiration, not guarantees):
- https://github.com/Dr-klo/pomodoro-tracker — per-project sessions and timer controls.
- https://www.reddit.com/r/androidapps/comments/1q47ehu/self_promotion_megathread/
  — actionable countdown notification example; user reports also expose OEM delays.
- https://jirehkong.medium.com/pomofocus-redesign-ux-case-study-fc3f6a01693c
  — reduce friction to starting work; a small case study, not universal evidence.
X searches yielded no usable direct source.

Platform references:
- https://developer.android.com/develop/background-work/services/alarms
- https://developer.android.com/about/versions/14/changes/schedule-exact-alarms
- https://developer.android.com/develop/ui/views/notifications/notification-permission
- https://developer.android.com/reference/android/app/Notification.Builder

Acceptance: deterministic timer transitions/pause/expiry/idempotency; midnight and
DST/reminder suppression cases; real Room v1→v2 migration and preserved notes;
v1/v2 backup round trips and invalid-import rollback; process recreation recovery;
notification actions and denied permissions; small-screen/large-font rendering.
Run testDebugUnitTest, lintDebug, assembleDebug separately with one worker.
Verify APK signature/package/update version against 0.1. Document physical-phone
notification, screen-off and reboot checks separately; never claim unrun checks.

## Scope approval

Core scope above was approved; the user requested a final decision after reading
the complete plan. Additional researched options were all selected by the user:
Q: save a quick session note while working (2,000 characters, explicit save and
visible saved status; recover saved text after process death).
N: test notification and a permissions/channel status panel using existing alerts.
B: a voluntary 10-minute break after a finished focus session; never auto-start,
never credit streak or focus time; use the same single timer and persistence.
Approved package is core + Q + N + B; execution is inline with a final independent review.
See ../research/2026-10-22-ember-v02-research.md for evidence and deferred ideas.
The earlier standalone Insights dashboard is deferred. No Git commit is possible
unless this existing non-Git project is separately initialized.

## Approved Notebook clarification

Each task has a Notebook containing its saved focus-session entries. Each entry
has an optional topic title (max120 characters) and note (max2,000). Both may be
blank, so non-learning tasks need no notebook ritual. Save during or after the
session; later open titled entries in task Notebook to read them. Keep session
dates/status and existing daily notes available. No filesystem folder permission.
