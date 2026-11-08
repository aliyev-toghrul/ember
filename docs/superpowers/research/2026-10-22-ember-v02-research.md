# Ember 0.2 Research and Decision Record

Date: 2026-10-22. Purpose: choose practical additions for Toghrul's native offline
Android tracker. Core sessions/reminders are approved; additions below are options,
not silently expanded scope. Default focus duration is 50 minutes by user choice.

## Method and limits

Searched Reddit, GitHub, Medium and X for task-linked timers, session notes,
notification controls, interruptions, reminders and background reliability.
Opened relevant pages rather than relying only on result snippets. Product
claims show what their authors describe, not independently measured reliability.
Reddit comments and Medium personal experiences are qualitative inspiration,
not representative research or proof of improved learning. Android technical
claims below come from official Android documentation.

Direct X attempts:
- https://x.com/porotimer/status/1910263519649710571 — 403 Forbidden.
- https://x.com/TickTick — 403 Forbidden.
Targeted x.com/twitter.com searches also failed to expose usable original post
text. No claims or feature choices are attributed to unseen X content. No login,
account creation, posting or scraping workaround was attempted.

## Sources inspected and what they change

1. [Reddit: Pomodoro/focus-app discussion](https://www.reddit.com/r/productivity/comments/1ie9pru/)
   (2025 discussion). Includes frustration about unlocking to pause a timer and
   motivation from accumulated activity. Supports notification controls and
   visible work history; not a reason to adopt punitive gamification.
2. [Reddit: actionable gym timer](https://www.reddit.com/r/androidapps/comments/1q47ehu/self_promotion_megathread/)
   (2026 thread). Developer describes countdown notification controls; a user
   reports background timing delay. Supports outside-app actions and explicit
   screen-off phone testing. Its technical assertions are not treated as API facts.
3. [Reddit: constant reminders](https://www.reddit.com/r/androidapps/comments/1t6z86z/reminder_app_with_constant_notifications/)
   (2026 thread). Requester loses reminders after accidentally dismissing them;
   replies discuss sticky reminders and excessive notifications. Keep the user's
   chosen bounded second reminder and a clear Skip today action.
4. [GitHub: PomodoroTracker](https://github.com/sbwcwso/PomodoroTracker)
   README inspected. Links tasks, saved sessions, interrupted work and quick notes;
   avoids silently switching the active task. Supports Q and durable interrupted
   history. Its Electron/Capacitor architecture and Markdown feature set do not
   fit Ember's native stack; borrow interaction ideas, not code or dependencies.
5. [GitHub: Dr-klo/pomodoro-tracker](https://github.com/Dr-klo/pomodoro-tracker)
   README inspected. Describes per-project presets, reports and a central timer.
   Supports one source of timer truth. A foreground-service design is an example,
   not a requirement; Ember can use persisted deadlines and OS alarm delivery.
6. [GitHub: Tomato](https://github.com/nsh07/Tomato)
   README inspected. Describes today/week/month statistics and timer customization;
   its Now Bar/Live Updates support is for Android 16+. Do not promise those
   platform features on this Android 14 phone. Actual focus-time ranking is a
   future option once Ember has recorded time, not a retrofit of old check-ins.
7. [Medium: Pomofocus UX case study](https://jirehkong.medium.com/pomofocus-redesign-ux-case-study-fc3f6a01693c)
   (2022). Author describes a small eight-student exercise and reducing friction.
   Supports keeping Start prominent and avoiding settings clutter. Small sample;
   its findings about rankings do not override this user's requested leaderboard.
8. [Medium: writing with Pomodoro](https://medium.com/technical-excellence/how-im-using-pomodoro-timers-to-write-and-edit-my-first-novel-34f3520b5f59)
   (2024). Public preview mentions 25/5 and 50/10 configurations. Only the visible
   portion was available; this is personal experience, not evidence that 50/10 is
   medically or scientifically optimal. It inspires voluntary B; default 50 is
   independently the user's explicit choice.
9. [Focusmeter: notification help](https://focusmeter.app/help/topics/notifications.html)
   Product's own help describes a sound/vibration test and OEM reliability issues.
   Strong practical inspiration for N; testing a notification while app is open
   does not prove background alarm reliability.

## Candidate comparison — recommendations, not approved additions

| ID / option | Concrete benefit | Added complexity / limitation | Recommendation |
| --- | --- | --- | --- |
| Q: saved quick note during session | Capture an ML insight or next step without changing apps; same note appears at finish/history | Explicit Save and saved state; no Markdown engine or new note table | Include now |
| N: test alert + delivery status | Check permissions/channels and hear the actual end alert before a 50-minute session | In-app test proves posting only; separate screen-off test remains necessary | Include now |
| B: voluntary 10-minute break | A coherent 50/10 workflow; user decides when to start next focus | Adds FOCUS/BREAK states, recovery, backup and exclusion tests | Optional now |
| Focus-minute leaderboard | Distinguish time invested from completion frequency | More chart/ranking UI and cross-midnight allocation decisions | Later, after recorded usage |
| Learning note prompts | Learned / blocked / next step template for ML study | Can fit Q as optional placeholder; never require all answers | Use lightweight copy, no new subsystem |
| One-tap 10-minute starter | Lower starting barrier on a difficult day | Custom duration already covers it; a preset is enough | No separate feature |
| Home-screen widget | Start/check in without opening dashboard | Separate widget lifecycle, refresh and accessibility surface | Later |
| Weekly focus target | Personal goal without other people's competition | Goal edit history, partial days and interruption policy | Later |
| Local backup reminder | Encourage a second copy before phone loss | More reminders; SAF export still requires destination choice | Later; retain clear backup guidance |
| Ambient audio / app blocker / streak freezes | Possible appeal for some workflows | Audio assets, sensitive permissions or changed streak rules | Exclude from 0.2 |
| API/cloud dashboard | Future personal analytics | Auth, sync conflicts, network/privacy and backend ownership | Separate project slice |

## Technical double-check

- [Alarm scheduling](https://developer.android.com/develop/background-work/services/alarms):
  OS alarms operate outside the process. Inexact delivery can lag; a repeating
  in-process coroutine is not a reliable background reminder. Re-register after
  reboot. Use one-shot events and recompute local daily time for DST.
- [Android 14 exact access](https://developer.android.com/about/versions/14/changes/schedule-exact-alarms):
  SCHEDULE_EXACT_ALARM is denied by default for many new installs. Check access
  on every schedule and handle revocation; do not substitute USE_EXACT_ALARM.
- [Notification permission](https://developer.android.com/develop/ui/views/notifications/notification-permission):
  Android 13+ requires notification runtime consent. Ask in feature context;
  denied permission cannot disable manual streak check-in or focus timing.
- [Doze](https://developer.android.com/training/monitoring-device-state/doze-standby):
  allow-while-idle alarms are rate-limited. Coalesce due work; do not claim exact
  background alerts for arbitrarily short back-to-back timers under all modes.
- [Notification builder](https://developer.android.com/reference/android/app/Notification.Builder):
  native countdown avoids per-second app wakeups; setTimeoutAfter is available
  at Ember's min SDK 26. Countdown display and sound-at-expiry are separate jobs.
- [Android 14 notification behavior](https://developer.android.com/about/versions/14/behavior-changes-all):
  ongoing notifications can be dismissed while unlocked. Session state must not
  depend on whether the notification is still visible. Respect lock-screen
  privacy; do not expose session notes in notification text.
- [SystemClock](https://developer.android.com/reference/android/os/SystemClock):
  elapsedRealtime includes device sleep and is monotonic within a boot. Persist
  a wall-clock recovery deadline as well; wall-clock changes across a powered-off
  interval cannot be reconstructed perfectly.
- [Room migrations](https://developer.android.com/training/data-storage/room/migrating-db-versions):
  preserve v1 schema history and test a real v1→v2 opening. In-memory fresh-schema
  tests alone do not prove installed-user data preservation.

## Decision and verification record

Recommended: approved core (50-minute default) + Q + N; B only if selected.
Preserve today's daily streak rules and saved notes. No silent conversion of
old completions into focus minutes. No extra production library is needed.

The implementation plan must cover migration, v1/v2 import, active-session
normalization, stale actions after restore, permission denial/revocation,
midnight/DST, screen-off and repeated expiry. Before delivering an APK, distinguish
JVM/render evidence from actual Infinix notification reliability. This document
records research; no new application behavior has been implemented or tested.

## User's final selection

Approved core + Q + N + B, with inline implementation and final independent
review. Q was refined into a task-owned Notebook with optional per-session topic
title and note, readable afterward. Focus default50 minutes; voluntary break10.
Late reminders/follow-ups expire at their originating local midnight, preserving
the next day's chosen reminder time. No reviewed third-party source code copied.
