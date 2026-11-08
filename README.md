# EMBER

A personal Android streak dashboard built for Toghrul: graphite surfaces, an
ember flame, independent task streaks and a horizontally paged task board.

## Developer workflow

Current state and evidence: [docs/STATUS.md](docs/STATUS.md).

- First in each checkout: `./scripts/ember-setup --sdk /home/jowker/Projects/ember/.tooling/android-sdk` (reuse existing tools; create checkout-local AVD/config).
- Open Studio after setup: `./scripts/ember-studio`.
- KVM check / selected Pixel5 AVD: `./scripts/ember-emulator check`, then `start`.
- Keep `start` in the foreground and wait for its verified ownership/boot message. Only the owning checkout can install, launch or stop.
- After emulator boot: `./scripts/ember-emulator install` and `launch`; stop with `stop`.
- [Preview and resource instructions](docs/workflow/visual-development.md).
- [Branches, worktrees, CI artifacts and recovery](docs/workflow/version-control.md).

## What it does

- Create categories and tasks with descriptions, icons and creation dates.
- Complete a task once per local day; undo today's completion when needed.
- Track current/best streaks, a 12-week activity heatmap and daily notes.
- Compare task consistency over seven days, thirty days or all time.
- Start a task-linked focus session whenever you want: 50 minutes by default,
  configurable from 1–180 minutes, with pause/resume and an optional 10-minute break.
- Follow the countdown from Android notifications, including pause/resume actions.
- Save optional topic titles and notes in each task's Notebook; reopen past entries.
- Keep one optional next step per task, visible before and during focus; preserve
  previous and completed steps in Notebook → All activity.
- Set an optional local daily reminder per task, with at most one repeat after 15 minutes.
- Archive tasks without losing history; export and restore JSON backups.
- Work offline without an account, network permission or analytics.

## Connected work in 0.4

Today shows your saved next step and last unresolved point. Progress combines
existing Notebook activity with optional roadmaps: choose an existing task, add
an outcome and milestones with explicit finish conditions, then select one to
work on. Start real focus from Today or Progress; stop early with **Stop and save
work** or use **Save work / return point** after the timer finishes.

Save what you did, a blocker and the next starting point. **Support & evidence**
adds optional independent contribution, support label, repository link and a link
to an existing same-task Notebook entry without copying its text. Create a Recall
question from a saved work record. Try an answer or explicitly attempt mentally,
reveal your reference, self-assess and choose your own next review date.

Milestone completion is explicit and reversible; it awards no daily check-in.
Timer, saved work, Recall and streak completion remain distinct. Roadmaps and
reflection are optional for ordinary habits. No example progress is inserted.

Version0.4 upgrades Room3→4 and exports backup4, accepting backups1–4. Older APKs
cannot read the new database/backup; retain a pre-update export. Verification and
physical-device limits: `docs/verification-v04.md`.

## Install on your phone

For the 0.4.0 update, use `~/Downloads/Ember-0.4.0.apk`. Keep the installed Ember
app and install over it; uninstalling would delete local records. Export a backup
from Settings before updating. Build output is `dist/ember-debug.apk` (or
`app/build/outputs/apk/debug/app-debug.apk`). Transfer it to the phone with USB,
Quick Share or your preferred file-transfer method. Open the APK in the phone's
Files app, allow that app to install unknown apps if Android asks, and tap
Install. No Play Store account or developer options are needed for this method.

For USB installation with developer options and USB debugging enabled:

```bash
adb devices
adb install -r dist/ember-debug.apk
```

Confirm the phone's USB authorization prompt. The package is
`dev.toghrul.ember`; it requires Android 8.0 or later. Infinix Hot 50 Pro is the
intended first device. Physical-device validation is recorded separately in
`docs/verification.md`; a built APK alone does not prove device behavior.

This is a locally signed debug build for personal testing. Future updates must
use the same signing key to preserve in-place updates. A different computer's
debug key may require uninstalling first; export a backup before uninstalling.
Release signing should be configured before long-term distribution.

## Build and test

Use Java 17, Android platform 35, SDK build-tools 35.0.0 and Gradle 8.12.1.
Set `sdk.dir=/absolute/path/to/android-sdk` in `local.properties`; the local
setup uses `.tooling/android-sdk`. Install SDK components through Android
Studio's SDK Manager or `sdkmanager 'platforms;android-35' 'build-tools;35.0.0'`.

```bash
./gradlew testDebugUnitTest --no-daemon --max-workers=1
./gradlew lintDebug --no-daemon --max-workers=1
./gradlew assembleDebug --no-daemon --max-workers=1
```

Initial builds download dependencies. Builds intentionally use one worker and a
small Java heap for this 8GB development machine. Do not run an emulator alongside
builds when memory is low.

## Daily rules and privacy

Yesterday's streak stays active until today ends. Missing a whole calendar day
resets the current streak; best streak and recorded history remain. Only today's
completion is editable. Undo explicitly withdraws that day's credit and may
reduce the best streak. Future entries never count toward statistics.

Completion dates use the phone's local calendar date. Changing time zones does
not rewrite history. There is no server clock or anti-cheat system. Leaderboard
counts completed days, not time spent or task difficulty.

Data lives in the app's local Room database. Uninstalling removes it. Use Settings
to export a backup; importing replaces current data only after confirmation and
complete validation. Backup files contain your task text and notes: store them
somewhere private. The app does not transmit them.

## Sessions, Notebook and notifications

Open a task and choose **Start focus session**. Under **Focus & reminders**, set
its duration or enable a daily reminder time. Sessions are independent of that
reminder time. Pause/resume from the app or notification. Android 14 allows
swiping away an ongoing notification; that does not cancel the saved timer.

During focus, an optional **Topic title** and **Session note** can be saved to
that task's **Notebook & activity**. Save is explicit; unsaved edits are marked.
Learning notes show only sessions with a title or note; All activity also shows
untitled sessions, breaks and old daily check-in notes. A session finishing does
not award streak credit: choose **Complete task today** to credit the local day
at confirmation. Breaks never award credit or add focus time. A cancelled session
keeps elapsed work and saved notes.

Use **Add next step** in task details or the focus screen to save one concrete
starting point (up to 300 characters). After focus finishes, you can update it
before closing the session. Saving different text retains the previous step;
leaving it empty clears the current step while keeping history. **Mark step done**
closes only that step: task completion, streaks and session notes remain separate.
Find current, previous and done steps under **Notebook & activity → All activity**.
Archived tasks show their step without editing controls.

Allow notifications when requested. Settings → Notifications & timing offers a
test alert and Android settings links. On Android 12+, allow **Alarms & reminders**
for precise background timing; without it Android may delay alerts. Sound and
vibration respect channel settings, silent mode and Do Not Disturb. A test alert
only checks posting/sound; test a real session with the screen off as well.

Starting/checking in/skipping a task suppresses its remaining reminders for today.
An active focus session suppresses other reminders without replaying them later.
The repeat is 15 minutes after actual initial delivery, so delayed notifications
do not arrive as a burst. Editing reminder settings does not reset today's limit.

Saved sessions recover after ordinary closes and reboot. Android **Force stop**
blocks background delivery until Ember is reopened; OEM battery restrictions can
also affect alerts. Reboot/launch recovers overdue work without replaying old
sounds. The phone clock is used for recovery after reboot.

Version 0.3 accepts old v1/v2 backups and exports v3 including next-step history.
The database upgrades additively to schema 3, preserving existing task, session
and check-in records. Older APKs cannot read schema 3 or v3 backups; keep your
pre-update backup if you might need to return to an older version.
Restore replaces data after validation; imported active timers become interrupted
history, and imported reminders stay disabled until explicitly enabled. Backups
remain limited to 8 MB. Existing streak-based leaderboard semantics are unchanged.

## Development

`domain/` owns date/statistics rules, `data/` owns Room and backup validation, and
`ui/` contains Compose screens. `reminders/` owns OS alarms and notifications. Stable record IDs and versioned storage provide
a foundation for a future personal API. No server integration ships yet.
See `AGENTS.md` and `docs/superpowers/` for contributor guidance and the approved
design. SDK archives and build artifacts are intentionally ignored.

A reminder and its repeat belong to the same local date. A reminder close to
midnight will not create a repeat on the following day or consume that day's
allowance. Missed previous-day reminders are not replayed.

Version 0.2.1 refreshes statistics on local date, clock and timezone changes,
keeps restored daily note drafts with their original task/date, clears the task
editor after successful saves, and repairs Back after task notifications.
The per-task missed-day rule preserves best streaks and completion history.
See `docs/verification-v021.md` for tests and device-check limits.

See `docs/verification-v03.md` for next-step migration, interaction, backup and
APK verification evidence.
