# Ember 1.1.0-alpha1

Debug-signed preview build. Not yet tested on a physical device or emulator.

## Install

Build with `./gradlew assemblePreview --offline --no-daemon --max-workers=1`, then
`adb install -r app/build/outputs/apk/preview/app-preview.apk`, or copy the APK to the phone and open it.

It installs as **Ember 1.1** (`dev.toghrul.ember.next`) beside an existing Ember. Nothing is shared or migrated
in place. To bring data over: export a backup in the old app (Settings), then import it in Ember 1.1.
Import replaces the data in Ember 1.1 and turns reminders off until you enable them again.
Turn reminders off in one of the two apps to avoid duplicate notifications.

## What works

- Everything from 0.5.0: tasks, streaks, calendar, work records, recall, reminders, phone-usage summary.
- Task "Focus" opens a preparation screen with three modes: **Countdown** (1–1440 minutes),
  **Stopwatch** (no target), **Log past work**.
- Pause, **Pause as interruption**, early **Finish**; breaks and interruptions are recorded separately.
- Optional check-in: difficulty, focus, starting and ending energy, outcome, goal. Skipped values stay
  "Not recorded".
- Backup format v5; imports backups from earlier versions.

## Not in this build

- Today / week / month recorded-time view, light theme, Ask Ember (Q&A).
- Google Tasks sync (needs OAuth credentials).
- Per-session phone-usage exposure, analytics, planner, full data export and delete-all.
  To delete everything, clear the app's storage in Android settings.

## Known limits

- A stopwatch running across a reboot counts the time the phone was off.
- Reviewed sessions are read-only, including their check-in.
