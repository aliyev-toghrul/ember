# EMBER — Personal Android Streak Dashboard

Status: approved by the user on 2026-10-21; implementation and verification in progress.

## Purpose and confirmed requirements

Build a personally styled Android application for Toghrul to maintain learning
and work habits. It should feel like a thoughtful technical instrument with a
dark theme and fire identity. Each user-created task has an independent streak,
description and creation date. Users create categories and assign tasks to them.
A personal leaderboard reveals which tasks receive the most consistent attention.
The dashboard grows horizontally rather than becoming an endless vertical list.
The user has confirmed daily completion: one credit per local calendar day,
a missed day resets the current streak, and the personal best remains.

## Proposed builder decisions

These are recommendations, not preferences already confirmed by the user.

- Working name: EMBER. English interface; Azerbaijani conversation/document handoff.
- Native Kotlin with Jetpack Compose and Material 3 components styled to this design.
- Android 8.0/API 26 minimum, subject to the user's phone model. Target a current
  stable Android SDK and select mutually compatible, pinned build dependencies
  from official documentation during implementation.
- Offline operation with Room storage; a ViewModel bridges storage and UI.
- No account, server, analytics, advertising, subscription or API credentials.
- Stable UUID identifiers and a schema version make later API integration possible.
  No speculative synchronization engine or inactive API settings in this version.

## Art direction

Use charcoal (#101113), elevated graphite (#1B1D20), ivory (#F2EFE9), muted gray
(#A5A7AD), and ember orange (#FF7A38). Reserve orange for fire, completion and
selected controls. Use a clear system sans for reading and a monospace face for
small numeric labels. Large streak numerals carry the visual hierarchy.

Draw a custom vector flame with a restrained glow. A short completion pulse and
subtle flame motion provide feedback; respect disabled system animations.
Avoid continuous particles, busy gradients, tiny text or fake live statistics.
Controls have at least 48dp touch targets, readable contrast and TalkBack labels.
Support font scaling, display insets and small screens without clipping.

## Screens and flows

### Dashboard

Top row: EMBER mark, date, and settings action. A compact hero shows a flame,
the longest currently active task streak, and today's completed/active task count.
With no tasks, show an inviting empty state and Create task action; do not invent
sample streaks or count demo history as real activity.

Category filter chips include All. The task area uses horizontal paging and a
two-column grid. One or two tasks receive larger cards; three or more use two
rows of two cards per page where screen height permits. Smaller heights or large
font scales reduce page capacity rather than shrinking touch targets or text.
Pagination markers communicate how to reach additional tasks. Dashboard task
order stays stable during completion; leaderboard sorting never moves cards.

Each card shows task icon/accent, name, category, current streak and today's
completion control. Opening a card and completing it are distinct actions.
Bottom navigation: Dashboard, Leaderboard. A prominent Add action creates tasks.

### Task creation and editing

Fields: required name (1–80 trimmed characters), optional description (up to
2000 characters), category, and a small preset icon/accent selection. Category
creation is available here with a required unique case-insensitive name (1–40
trimmed characters). Uncategorized is available without creating a category.
Errors preserve the user's input. Creation date is automatic and read-only.

### Task detail

Show name, description, category and local creation date; current streak,
best streak, total completions; the last 12 weeks as an activity heatmap;
and an accessible textual summary of activity. Complete or undo today only.
Allow an optional short note on today's completion. Editing task metadata keeps
history. Archive hides a task from daily obligations and the default leaderboard
while preserving its history; archived tasks remain accessible in Settings and
can be restored. Restoring does not manufacture completions for missed days.
Permanent deletion and retrospective calendar editing are outside version one.

### Personal leaderboard

Rank non-archived tasks by completed days for Last 7 days, Last 30 days and All
time. Ranges include today and use calendar dates. Display completion count and
share of recorded completions in the selected range. Ties use current streak,
then creation time, then UUID. Explain that ranking measures consistency, not
time spent or difficulty. Tasks with zero completions are displayed as zero;
an empty dataset gets an explicit empty state.

### Settings and data protection

Export a versioned JSON backup through Android's document picker and import a
previous backup. Import validates the entire file and rejects invalid versions,
duplicate IDs, invalid dates and broken references without modifying stored data.
An explicit replace-data confirmation precedes one atomic restore transaction.
Archive management and app version are included; no nonfunctional API controls.

## Daily and persistence rules

Store creation timestamps in UTC and completion dates as local ISO dates, with
the device time zone captured for each completion. Only one completion per
(taskId, localDate); repeated taps and reloading cannot add extra credit.
Current streak counts backward from today when completed today, otherwise from
yesterday; yesterday's streak stays active until today's opportunity expires.
If neither today nor yesterday is completed, current streak is zero. Best streak
is computed from all completion dates and remains after a missed day; undo may
recompute it because that completion was explicitly withdrawn.

Refresh on foreground entry and local midnight. Stored dates do not move when
the time zone changes. Travel follows the device's new local date for future
completion; there is no server-backed anti-cheat. Notes and edits persist across
process death. Completed state is derived from storage, never only from UI state.

## Architecture and boundaries

Single Android app module with UI, data and pure streak/statistics functions.
Tables: Category, Task and Completion (composite unique task/date key). Keep
queries and transactions out of composables. Version database schemas explicitly.
No dependency injection framework, background sync service, web dashboard,
notifications, focus timer, widgets, streak freezes or social leaderboard yet.
Any future API should consume the stored records through the data layer.

## Delivery and acceptance

- Deliver source in ~/Projects/ember and a locally installable signed APK,
  with exact build and phone installation instructions in README.md.
- Verify create/edit/category filters, completion/undo, history persistence,
  archive/restore, leaderboard ranges, empty states and backup round trips.
- Unit-test streaks across missed days, yesterday/today, duplicate completion,
  undo, year/month/leap-day boundaries and leaderboard ties/ranges.
- Test import rejection and atomicity. Run applicable Android unit tests, lint
  and assembleDebug with no more than two workers and no persistent Gradle daemon.
- Inspect the actual Android UI on a device or emulator if available. If neither
  can run, disclose that limitation; compilation does not prove visual quality.
- Stop temporary tooling after validation; do not leave resident test services.

## Environment evidence and open details

Java 17, adb and cached Gradle 8.12.1 are present. /opt/android-sdk currently has
no platform or build-tools packages. Install required official SDK components in
a project-local SDK rather than modifying the existing shared installation.
The phone was not connected during inspection. The user identified the phone as
Infinix Hot 50 Pro and reported software version 14.5.0. Minimum API 26 supports
Android 14; physical-device verification remains necessary for OEM-specific behavior.
Existing /home/jowker/AGENTS.md has been read and remains unchanged.

## References

- Native UI: https://developer.android.com/compose
- Horizontal paging: https://developer.android.com/develop/ui/compose/layouts/pager
- Offline data: https://developer.android.com/topic/architecture/data-layer/offline-first
- APK delivery: https://developer.android.com/build/building-cmdline
- Related product: https://loophabits.org/ (habit charts/statistics inspiration).
