# Google Tasks Read-Only Integration (Sprint S4)

- **API Endpoint:** `https://tasks.googleapis.com/tasks/v1` (`GET` only; zero write mutations).
- **Required OAuth Scope:** `https://www.googleapis.com/auth/tasks.readonly`.
- **Implementation:**
  - `data/GoogleTasksClient.kt`: `GoogleTasksApiClient` behind injectable `GoogleTasksTransport` (default `HttpUrlConnectionTransport`), supporting `nextPageToken` pagination, `If-None-Match` / `304 Not Modified`, `updatedMin` + `showCompleted=true&showHidden=true&showDeleted=true`, RFC-3339 date-only `dueDate` (`YYYY-MM-DD`) parsing, bounded `429`/`403`/`5xx` exponential backoff, and strict OAuth token redaction (`sanitizeSyncError`).
  - `data/GoogleTasksSyncRepository.kt`: atomic upsert into Room `v6` (`google_task_lists`, `tasks`, `sync_state`), global deduplication on `(sourceProvider='GOOGLE_TASKS', externalTaskId)` (handling `tasks.move` list changes without creating duplicates), and soft-archiving tombstones (`externalDeleted`, `externalHidden`) without deleting local session/completion history.
- **Offline Fallback & External Blocker B1:** When OAuth credentials are not configured (`accessToken == null`), `syncReadOnly()` records `NO_CREDENTIALS` in `sync_state` and local task creation/editing continues offline without error. Live network sync against Google's servers remains externally unverified until OAuth credentials are provided by the user.

## Live setup (user steps, 2026-11-29)

1. Google Cloud project with **Google Tasks API** enabled.
2. OAuth consent screen: External, **Testing**, the user's Gmail as a test user, scope `.../auth/tasks.readonly`.
3. OAuth client ID of type **Android**: package `dev.toghrul.ember.next`, SHA-1 of this laptop's debug key
   `CF:7D:F0:5F:28:D6:10:C5:3D:FF:B6:09:10:61:9C:4A:29:6E:74:3F`. Android clients have no secret; nothing is stored in the repo.
4. Still to build: in-app authorization with Google Play services `AuthorizationClient` (`play-services-auth`, not in the
   offline Gradle cache; needs the user's approval to download), passing the short-lived access token to `syncReadOnly()`.
   Tokens are held in memory only and never written to Room, backups or exports.

An APK signed with a different key (another laptop, a release keystore) needs its own SHA-1 added to the client.
