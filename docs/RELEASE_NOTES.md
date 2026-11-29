# Ember 1.1.0-rc3

Debug-signed preview build. rc2 ran on a phone; rc3 has not yet been tested on a device.

## Install

Copy `dist/Ember-1.1.0-rc3-preview.apk` to the phone and open it (allow "install unknown apps" for your file
manager once), or run `adb install -r dist/Ember-1.1.0-rc3-preview.apk`.

It installs as **Ember 1.1** (`dev.toghrul.ember.next`) beside Ember 0.5.0. Nothing is shared or migrated in place.
To bring data over: export a backup in the old app (Settings), then import it in Ember 1.1. Import replaces the
data in Ember 1.1 and turns reminders off until you enable them again. Keep reminders on in only one app.

Updating from alpha1, rc1 or rc2: open the new APK and choose Update. Same app ID and signing key; export a backup first.

## New in rc3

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

- **Google Tasks** (read-only): Settings → **Connect Google Tasks** → pick your Google account → allow read-only access.
  Your tasks appear as Ember tasks. Ember never changes Google Tasks. Works only with this laptop's build (its signing key
  is registered with Google) and the Google account added as a test user. Not yet tried on a real phone.
- **Phone usage**: needs Usage Access, granted from Settings in the app.

## Known limits

- A stopwatch running across a reboot counts the time the phone was off.
- Reviewed sessions are read-only, including their check-in.
- An export that contains a phrase such as "access_token" in your own notes is refused by the secret check.
