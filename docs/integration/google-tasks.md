# Google Tasks Read-Only Integration (Sprint S4)

- **API Endpoint:** `https://tasks.googleapis.com/tasks/v1` (`GET` only; zero write mutations).
- **Required OAuth Scope:** `https://www.googleapis.com/auth/tasks.readonly`.
- **Implementation:**
  - `data/GoogleTasksClient.kt`: `GoogleTasksApiClient` behind injectable `GoogleTasksTransport` (default `HttpUrlConnectionTransport`), supporting `nextPageToken` pagination, `If-None-Match` / `304 Not Modified`, `updatedMin` + `showCompleted=true&showHidden=true&showDeleted=true`, RFC-3339 date-only `dueDate` (`YYYY-MM-DD`) parsing, bounded `429`/`403`/`5xx` exponential backoff, and strict OAuth token redaction (`sanitizeSyncError`).
  - `data/GoogleTasksSyncRepository.kt`: atomic upsert into Room `v6` (`google_task_lists`, `tasks`, `sync_state`), global deduplication on `(sourceProvider='GOOGLE_TASKS', externalTaskId)` (handling `tasks.move` list changes without creating duplicates), and soft-archiving tombstones (`externalDeleted`, `externalHidden`) without deleting local session/completion history.
- **Offline Fallback & External Blocker B1:** When OAuth credentials are not configured (`accessToken == null`), `syncReadOnly()` records `NO_CREDENTIALS` in `sync_state` and local task creation/editing continues offline without error. Live network sync against Google's servers remains externally unverified until OAuth credentials are provided by the user.
