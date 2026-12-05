# Google Tasks Integration

Two-way for completion status only, limited to three lists. Updated 2026-12-06 (1.1.0-rc4).

- **API:** `https://tasks.googleapis.com/tasks/v1`. Reads with `GET`; writes only a task's status with `PATCH`
  (sent as `POST` + `X-HTTP-Method-Override: PATCH`, because `HttpURLConnection` rejects the PATCH verb).
- **Scope:** `https://www.googleapis.com/auth/tasks` (read/write). rc2–rc3 used `tasks.readonly`; installs that granted
  only read-only access are asked once more (Today shows "Google Tasks needs your OK once").
- **Allowlist:** only lists titled **Manage**, **University**, **Projects** (`domain/HomepageTasks.kt`). Matching
  ignores case, punctuation, emoji and spacing ("Projects:" matches; "Practice & Projects" does not). Other lists are
  never fetched; their cached rows are pruned on sync, cached task rows are kept so focus history survives.
- **Implementation:**
  - `data/GoogleTasksClient.kt`: pagination, `If-None-Match`/304, `updatedMin`, `showCompleted/Hidden/Deleted`,
    bounded 429/403/5xx backoff, token redaction, `setTaskCompleted()` (status `completed` / `needsAction` with
    `completed: null`). HTTP 403 messages distinguish read-only tokens and a disabled API.
  - `data/GoogleTasksSyncRepository.kt` `sync(token)`: (1) push queued completion changes, (2) pull allowlisted lists.
    A list not cached yet is fetched in full (no `updatedMin`), so renaming a list into the allowlist brings its
    older tasks. The incremental cursor overlaps 10 minutes to absorb phone clock skew. Google's completion state is
    mirrored as an Ember completion on the day Google recorded it; reopening clears it. A task with a pending
    change keeps Ember's state. Never imports history Ember never had (deleted/hidden tasks, tasks completed before
    today). A process-wide mutex keeps the app and the worker from pushing the same change twice.
  - `data/GoogleTasksOutbox.kt`: pending completion changes in SharedPreferences (task id, list id, flag only),
    latest change per task wins; survives restarts.
  - `data/GoogleTasksAuthorizer.kt`: Play services `AuthorizationClient`; silent token for background use; readable
    failure messages with Google's status code (10 = package/signing key not registered).
  - `data/GoogleTasksSyncWorker.kt`: periodic WorkManager sync (~15 min, network required); silent, no UI.
  - Triggers: Settings/Today sync button (interactive consent), app open/resume and every ~2 min while open (silent,
    2-minute throttle), the worker, and immediately after a completion change.
- **Ember → Google:** ticking a Google task, or **Task done** at the end of a focus session, completes it in Google;
  un-ticking reopens it. Title, notes, due date, list and deletion are never written. **Remove from Ember** archives
  locally only.
- **Today:** a completed Google task stays visible (ticked) on the day it was completed, then leaves its column.
- **Tokens:** held in memory for one sync call; never written to Room, preferences, backups, exports or logs.

## Live setup (user steps, 2026-11-29)

1. Google Cloud project with **Google Tasks API** enabled.
2. OAuth consent screen: External, **Testing**, the user's Google accounts as test users.
3. OAuth client ID of type **Android**: package `dev.toghrul.ember.next` (the **preview** build type), SHA-1 of this
   laptop's debug key `CF:7D:F0:5F:28:D6:10:C5:3D:FF:B6:09:10:61:9C:4A:29:6E:74:3F` (verified 2026-12-06).
   Android clients have no secret; nothing is stored in the repo.

Ship `assemblePreview` (`dist/Ember-<version>-preview.apk`). `app-debug.apk` has package `dev.toghrul.ember`, which is
not registered, so authorization fails with code 10 for every account. An APK signed with a different key (another
laptop, a release keystore) needs its own SHA-1 added to the client.
