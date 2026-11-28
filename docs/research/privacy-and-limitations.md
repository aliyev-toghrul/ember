# Ember V1.1 Privacy Architecture & Methodological/Technical Limitations

> **Status:** Sprint S1 (Milestone M1.B) privacy & limitations specification  
> **Baseline Evidence:** `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/data_extraction_rules.xml`, `data/Backup.kt`, `data/UsageStore.kt`, `data/AndroidUsageReader.kt`, `domain/UsageRules.kt`, [`2026-11-09-major-update-data.md`](../superpowers/specs/2026-11-09-major-update-data.md), and [`historical-archaeology.md`](../architecture/historical-archaeology.md).

---

## 1. Privacy & Data Governance Architecture

### 1.1 Local-First Storage & OS Backup Exclusions
- **Zero Cloud Analytics / Zero Third-Party Telemetry:** Ember stores all core entities, session intervals, experiment state, cached Google Tasks, and Android usage intervals locally inside Room (`EmberDatabase`).
- **OS Cloud/Device-Transfer Exclusion (`AndroidManifest.xml`, `data_extraction_rules.xml`):**
  - `android:allowBackup="false"` and `android:fullBackupContent="false"` remain enforced in `AndroidManifest.xml`.
  - `res/xml/data_extraction_rules.xml` explicitly excludes `root`, `file`, `database`, `sharedpref`, and `external` paths from both `<cloud-backup>` and `<device-transfer>`.
- **Permission Minimization (`v0.5.0` → S4 Scoped Network):**
  - Baseline `v0.5.0` declares **zero `INTERNET` permission** (only `PACKAGE_USAGE_STATS`, `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, `VIBRATE`).
  - Sprint S4 introduces `INTERNET` **strictly** for user-initiated, read-only OAuth `GET` requests (`https://www.googleapis.com/auth/tasks.readonly`) against `https://tasks.googleapis.com/tasks/v1`. Local tasks, sessions, and Android usage logs are never uploaded to Google Tasks or any external endpoint.

### 1.2 Lifecycle Distinction: `v0.5.0` Backup/Clear vs. S7 `DataLifecycleManager`
To prevent confusion between legacy `v0.5.0` partial mechanisms and V1.1's full-data lifecycle requirements (R7, Contract #7):

| Mechanism | Scope & Limits | Credentials / Secrets Handling | Persistence & Side Effects |
|---|---|---|---|
| **`v0.5.0` `Backup.kt` (`Snapshot` v4)** | Core 11 tables only (`categories`..`recall_attempts`), `MAX_BYTES = 8 MiB`. Excludes `usage_*` (`UsageStore.kt:12`) and V1.1 `v6` tables until updated/complemented. | No OAuth tokens exist in `v0.5.0`. | `EmberDao.restore()` calls `invalidateUsageCollectors()`, replaces core rows transactionally, and marks imported active sessions `INTERRUPTED`. |
| **`v0.5.0` `UsageStore.clearUsage(atMs)`** | Usage tables only (`usage_windows`, cascading `usage_intervals`). Does **not** delete habits, tasks, or sessions. | N/A | Disables usage collection (`enabled=0`), increments `generation`/`revision`, resets `collectionEpochId = "none"`, and advances `consentStartMs = readFloorMs = retainedFromMs = maxOf(atMs, readFloorMs, processedThroughMs ?: 0)` so retained OS events are never resurrected. |
| **S7 `DataLifecycleManager.exportFullArchive(JSON \| CSV)`** | Full archive of all user tables (core + `v6` sessions/`session_intervals`/`available_time_entries`/`google_task_lists`/`sync_state`/`experiment_config`/`daily_checkins` + `usage_sources`/`usage_windows`/`usage_intervals`). | **Explicitly excludes all OAuth access/refresh tokens, client secrets, and auth state.** | Streaming export without truncating `> 8 MiB` histories; optional research-anonymization mode hashes `packageName` values. |
| **S7 `DataLifecycleManager.deleteAllUserData(confirmationToken)`** | Atomic deletion across **all** user tables (`categories`..`usage_intervals`, `sync_state`, `experiment_config`, `daily_checkins`) plus clearing non-essential `SharedPreferences` and OAuth token store. | Revokes/clears cached OAuth tokens locally. | Executes inside a single Room transaction, advances usage `readFloorMs` / disables `UsageWork`, and verifies **zero residual user rows** (excluding `room_master_table` / SQLite metadata). External user-saved export files remain under user custody and must be deleted manually if desired. |

### 1.3 Android Package Anonymization & Work-Utility Allowlist Transparency
- **No App-Name Value Judgments (`2026-11-09-major-update-data.md`):** Ember never classifies installed apps into moralized *"productive"* vs. *"distracting"* labels automatically or mutates raw `UsageStore` device totals via display filters (`2026-11-09-major-update-data.md:44`).
- **Dual-Reporting Allowlist (S5/S6):** Users may optionally configure a local work-utility package allowlist (e.g., documentation reader, 2FA authenticator, terminal). When enabled, S6 reports **both** raw `exposureMs` (all foreground packages) and allowlist-excluded `exposureMs` side by side so analytical filtering stays auditable.
- **Per-Export Package Anonymization (S7):** When exporting research CSV/JSON archives for academic review (`supervisor-approval.md`), package identifiers (`usage_intervals.packageName`, `AppUsageRow.packageName`) can be replaced with deterministic per-export salted SHA-256 pseudonyms (`pkg_<hash>`) so personal app habits are protected while within-study app-switch patterns remain analyzable.

---

## 2. Methodological Limitations

1. **Missing Not At Random (MNAR) Lapses (Rubin, 1976; Epstein et al., 2015):** Missed logging days and skipped 1–5 ratings are likely correlated with exhaustion, illness, deadline stress, or distraction. Even with explicit `REST_DAY` / `ILLNESS_DAY` tags and strict `NULL != 0` separation, unrecorded high-strain sessions remain unobservable in complete-case estimates.
2. **Research Participation / Hawthorne Reactivity (McCambridge et al., 2014):** Active self-monitoring of focus, breaks, and expected duration can alter behavior (especially in Days 1–5). Mitigated via the pre-specified Days 1–5 vs. Days 6–30 sensitivity split, not eliminated.
3. **Single-Item Self-Report Ordinality & Subjective Bias (Sullivan & Artino, 2013; Parry et al., 2021):** `focusRating`, `difficultyRating`, `startingEnergy`, and `endingEnergy` are single-item 1–5 ordinal ratings lacking multi-item internal consistency ($\alpha$) and susceptible to post-session mood/outcome hindsight.
4. **Strict Non-Ergodicity & Non-Causality ($N = 1$, Fisher et al., 2018; McDonald et al., 2017):** Findings describe one individual's observed trajectory under specific life conditions (`RQ1`–`RQ5`). Serial autocorrelation (`AR(1)`) and unmeasured confounders (sleep quality, external deadlines, environment) preclude causal inference and population generalization.
5. **Telemetry Measures Foreground Resumed Activity, Not Attention:** `ANDROID_RESUMED_ESTIMATE_V1` records OS-reported resumed activity intervals (`UsageEvents`). It cannot observe laptop/desktop work, reading a static screen without interaction, or whether phone usage during a session was task-relevant vs. off-task.

---

## 3. Technical & Hardware Limitations (Codebase-Verified)

1. **Required S5 Extension of `AndroidUsagePlatform.eventType()` (`AndroidUsageReader.kt:65-79`, `UsageRules.kt:50-83`):**
   - In the `v0.5.0` baseline, `AndroidUsagePlatform.eventType()` maps only `ACTIVITY_RESUMED`, `ACTIVITY_PAUSED`, `ACTIVITY_STOPPED`, `DEVICE_STARTUP`, and `DEVICE_SHUTDOWN`, collapsing `SCREEN_INTERACTIVE` (`15`), `SCREEN_NON_INTERACTIVE` (`16`), `KEYGUARD_SHOWN` (`17`), and `KEYGUARD_HIDDEN` (`18`) into `UsageEventType.OTHER`, which `replayUsage()` (`UsageRules.kt:81`) ignores.
   - Until S5 extends `AndroidUsagePlatform` and `replayUsage()` to process screen/keyguard events, unclosed resumed intervals across screen-off/lock cannot be clamped at `SCREEN_NON_INTERACTIVE`/`KEYGUARD_SHOWN` and `pickupOrSwitchCount` cannot distinguish physical screen wakes/unlocks from in-session app switches.
2. **OS `queryEvents` Retention (~7–14 Days) vs. `UsageStore` 30-Day Retention:**
   - Android prunes raw `UsageEvents` after roughly ~7–14 days (OEM-dependent), whereas `UsageStore` retains ingested intervals for `30` rolling days (`UsageStore.kt:48, 289`) and `UsageCollector` queries a `<= 48`-hour lookback (`UsageCollector.kt:43`). Prolonged app non-execution (`> 48h` or `> 7–14d`) creates unrecoverable `DELAYED_COLLECTION` / `RETENTION_PRUNED` gaps (`PhoneExposureResult.coverageStatus = UNAVAILABLE_NO_DATA` or `PARTIAL`, `exposureMs = NULL`).
3. **API 30+ Locked-State `null`, Clock Jumps & Multi-Window Ambiguity:**
   - On Android 11 (API 30)+, `UsageStatsManager.queryEvents()` returns `null` when user-encrypted storage is locked (`!UserManager.isUserUnlocked()`), surfaced as `UNAVAILABLE_LOCKED` / `STORAGE_LOCKED` (`exposureMs = NULL`).
   - Manual system clock edits trigger `CLOCK_DISCONTINUITY` (>2s wall/elapsed divergence); multi-window repeated `ACTIVITY_RESUMED` without public `getInstanceId()` triggers conservative `INSTANCE_AMBIGUITY`.
4. **Physical Device Absence During Development (Blocker B2) & `v0.5.0` Physical Test Limits:**
   - `adb devices -l` shows zero attached devices in the build environment; S5 ingestion and session-window correlation must be verified offline via Robolectric and realistic `UsageEvents` / `dumpsys usagestats` fixtures until physical-device deployment.
   - Prior `v0.5.0` Infinix X6881 verification (`docs/workflow/personal-production-physical-2026-11-15.json`) noted that continuous locked-background alarm delivery, TalkBack audio output, physical hardware keyboard navigation, and overnight OEM 15-min WorkManager firing remain unestablished on physical hardware.
5. **Google Tasks Credentials Absence (Blocker B1):**
   - No local OAuth client credentials or Google API client libraries exist; S4 sync is verified via injectable HTTP transport and fixture suites against the official `tasks.googleapis.com/tasks/v1` specification.
6. **Container `tmpfs` Masking (Blocker B4):**
   - Inside the container execution environment, `/home/jowker/Downloads` and `/home/jowker/Documents` are masked as empty `tmpfs` overlays (`historical-archaeology.md:222-226`). All V1.1 UI design references and research artifacts are stored directly inside `/home/jowker/Projects/ember-v1.1/docs/` so automated builds and audits remain self-contained.
