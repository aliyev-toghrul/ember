# Ember 1.1.0-rc4

Debug-signed preview build (`dev.toghrul.ember.next`, signed with this laptop's debug key, the one registered with
Google for Google Tasks).

## Install

Copy `dist/Ember-1.1.0-rc4-preview.apk` to the phone and open it (allow "install unknown apps" for your file
manager once), or run `adb install -r dist/Ember-1.1.0-rc4-preview.apk`. Choose **Update** over Ember 1.1; data stays.

Use only the **preview** APK. A plain debug APK (`app-debug.apk`, package `dev.toghrul.ember`) is not registered with
Google, so Google Tasks can never connect from it (Google reports code 10). It is also the 0.5.0 app's package.

It installs as **Ember 1.1** (`dev.toghrul.ember.next`) beside Ember 0.5.0. Nothing is shared or migrated in place.
To bring data over: export a backup in the old app (Settings), then import it in Ember 1.1. Import replaces the
data in Ember 1.1 and turns reminders off until you enable them again. Keep reminders on in only one app.

## New in rc4

- **Google Tasks, two-way for completion.** Only your **Manage**, **University** and **Projects** lists are synced
  (names match regardless of case, punctuation or emoji; other lists such as Movie Wishlist are never fetched).
  Tasks you add in Google appear in Ember on open, every ~2 minutes while Ember is open, and about every 15 minutes
  in the background. Tick a Google task in Ember, or choose **Task done** after a focus session (any length), and
  it is completed in Google Tasks too; un-ticking reopens it. Completing a task in Google shows it completed in
  Ember. Completed tasks stay ticked for the rest of that day, then leave the column. Changes made offline wait and
  are sent on the next sync. Ember only changes a task's done/open status in Google: it never edits, moves or
  deletes anything there. Your first sync asks once for permission to manage tasks.
- **Clear connection errors.** If Google refuses, the message says why, with Google's code (e.g. code 10: wrong
  build). Settings shows the last sync time and any problem.
- **Today in three columns** (Manage, University, Projects): side by side on wide screens, stacked on phones and
  with large text. Each column has **+** to add your own task straight into it. Local tasks without one of these
  categories are listed under "Other local tasks".
- **Practice pool by topic.** Name tasks "Topic: …" and their hours pool together: "ML: Learn XGBoost" and
  "ML: Read a paper" both count toward **ML**, whether local or from Google, open or archived.
- **Remove from Ember** (Google tasks): the task leaves Ember for good and nothing changes in Google; its focus
  time stays in your pool. Local tasks are archived as before.
- **Reading without pressure.** Pages only: no pace, finish date, daily minimum or streak. Atomic Habits is the
  first suggestion, the page count matches your PDF, an "After breakfast" cue, "Continue from page X", and +5/+10
  on the home card.

## In rc3

- **New look.** A black base with glowing widget cards, one colour per meaning: focus is ember, reading violet,
  practice amber, streak green, recall rose and planning blue. Dot-matrix figures, pill toggles, Lucide icons, Geist
  type and the new flame logo. Light theme follows the same layout on warm paper.
- **Home dashboard.** Focus time (day, week or month) with this week's bars, the practice pool, your streak, the
  reading card and tasks with one-tap focus and complete.
- **Reading tab.** Add a book with its page count and a pace (10–40 pages a day); Ember sets the finish date. Log the
  page you reach each day (+5, +10, +20, +30 or the exact page). Each book shows pages needed per day, the last 7
  days (days without an entry stay empty, not zero) and your run of reading days. Your reading list is suggested
  as "Up next". Reading data is in backups (v6) and in export and delete-all.
- The practice pool is now on the home screen; before, it was only on the Progress tab.

## What works

- Everything from 0.5.0: tasks, streaks, calendar, work records, recall, reminders, phone-usage summary.
- Flexible sessions: **Countdown** (1–1440 min), **Stopwatch**, **Log past work**; pause, pause as interruption,
  early finish. Optional check-in (difficulty, focus, energy, outcome, goal); skipped values stay "Not recorded".
- Tasks have priority and an optional due date.
- **Stats** tab: overview, ten descriptive dimensions with `n` and uncertainty (hidden when `n < 5`), 30-day study
  tracker, and **Ask Ember**, an offline question box for your own records.
- **Planner**: enter available minutes; tasks are ranked with a written reason for each factor.
- Progress tab: recorded focus time for today / week / month, and the **practice pool**: lifetime recorded hours
  per task against a 10,000-hour reference line.
- Light and dark theme, following the system setting.
- Settings: backup export/import (v6; imports v1–v6), full JSON/CSV archive (optional app-name anonymisation), delete all data
  (type the confirmation phrase).
- Phone usage: screen-off and lock events now end app-use intervals; per-session phone exposure in Stats.

## Needs setup

- **Google Tasks**: Settings → **Connect Google Tasks** (or the sync button next to Tasks on Today) → pick your
  Google account → allow access. Works only with this laptop's preview build (its signing key is registered with
  Google) and Google accounts added as test users in the Google Cloud project.
- **Phone usage**: needs Usage Access, granted from Settings in the app.

## Known limits

- A stopwatch running across a reboot counts the time the phone was off.
- Reviewed sessions are read-only, including their check-in.
- An export that contains a phrase such as "access_token" in your own notes is refused by the secret check.
