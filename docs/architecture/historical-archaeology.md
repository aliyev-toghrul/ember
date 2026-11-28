# Ember Historical Repository Archaeology (Sprint S0)

> **Scope & Provenance:** Read-only forensic reconstruction of all historical Ember versions (`v0.1.0` through `v0.5.0`), linked Git worktrees, Room database schemas (`1.json`–`5.json`), preserved personal production snapshots (`before-0.5.0` and `after-0.5.0-first-launch`), and pre-Git source tarballs.  
> **Preservation Guarantee:** All original directories (`/home/jowker/Projects/ember`, `/home/jowker/Projects/ember-worktrees/*`, `.tooling/personal-production/*`) remain unmodified. SQLite inspections used `?immutable=1` URI mode exclusively.

---

## 1. Executive Summary & Canonical Baseline Decision

Ember's complete historical lineage comprises **four pre-0.5.0 versions** (`v0.1.0`, `v0.2.0`/`v0.2.1`, `v0.3.0`, `v0.4.0`), the current **`v0.5.0`** release (`main` @ `0a92fe9`), and **five linked Git worktrees** under `/home/jowker/Projects/ember-worktrees/`.

### Canonical Baseline Selection: `v0.5.0` (`main` @ `0a92fe9`)
**Decision:** `/home/jowker/Projects/ember` at `main` (`0a92fe9`, `versionCode = 6`, `versionName = "0.5.0"`, Room schema `v5`) is selected as the canonical baseline for isolated V1.1 development in `/home/jowker/Projects/ember-v1.1` (branch `v1.1/main`).

**Why `v0.5.0` (`0a92fe9`) strictly dominates `v0.1.0`–`v0.4.0` and all unmerged worktrees:**
1. **Strictly additive evolution (`50d19c2..0a92fe9`):** Transitioning from `v0.4.0` (`50d19c2`) to `v0.5.0` (`0a92fe9`) added `+10,807 / -108` lines across 140 files with zero core schema drops or core feature regressions.
2. **Complete migration & backup continuity:** Retains all additive Room migrations (`1→2→3→4→5`) and backward-compatible core JSON backup support (`v1..v4`).
3. **Foundational V1.1 subsystems already verified:** Includes the 144-test-verified Android phone-usage collector (`UsageStore`, `UsageRules`, `UsageBackground`, `AndroidUsageReader`), `CalendarScreen` / `DayDetailScreen` / `DayUsage` surfaces, and the modern dark navy `Theme.kt` / `FocusVisuals.kt` system.
4. **Physical-device upgrade proof:** Verified on the user's Infinix X6881 (Android 14) with an in-place same-signer upgrade from `v0.4.0` to `v0.5.0` (`Ember-0.5.0.apk`, SHA-256 `e973afa11d41fcc36f04467a41776ea2bb92759f583b5788362672794479993a`), migrating populated user data (`before-0.5.0` Room `v4` → `after-0.5.0-first-launch` Room `v5`) with zero user-record loss.
5. **Worktrees offer no superior unmerged Kotlin code:** Two worktrees (`infra-review`, `codex-data-design`) are already merged ancestors of `0a92fe9`; `codex-phone-usage` is at `0a92fe9`; `agy-focus-visuals` (`0763015`) was integrated at `7f07f5b`; and `agy-ui-exploration` (`2b97229`) contains only an HTML/JS/CSS visual prototype with zero Kotlin source.

---

## 2. Version-by-Version Chronology (`v0.1.0` – `v0.5.0`)

| Version (`versionCode`) | Date(s) | Exact Source Location & Archive SHA-256 | Schema & Backup | Implemented Features | What Worked vs. What Failed / Was Limited |
|---|---|---|---|---|---|
| **`v0.1.0`** (`code 1`) | `2026-10-21` (archive mtime `2026-10-22T18:46Z`) | `/home/jowker/Projects/ember/.superpowers/ember-v02/baseline/` & `baseline-source.tar.gz` (23,009 B; SHA-256 `204db1894d7fb795b63fc7cce623270bbabf5ceef62c1abc357c6b40020cab95`) | Room **`v1`** (`1.json`, 3 entities: `categories`, `tasks`, `completions`); Backup **`v1`** | Categories, tasks, once-per-local-day completions + daily note, current/best streaks (`Statistics.kt`), horizontally paged 2-column `Dashboard` (`Dashboard.kt:43`), `Leaderboard` tab (7d/30d/All, `Leaderboard.kt:22`), JSON SAF export/import, `allowBackup="false"`, zero `INTERNET` permission, graphite/orange `Theme.kt` (`#101113`/`#FF7A38`). 12 main `.kt`, 4 test `.kt`. | **Worked:** 29/29 unit/Robolectric tests, 0 lint errors, APK `38d9e26b...` (`docs/verification.md:10-23,52`). **Failed/Fixed in review:** incomplete backup JSON accepted, collapsed short-window layouts, restored note draft loss (`docs/verification.md:82-90`). **Limits:** 384 MiB metaspace warning; zero physical device, TalkBack, or keyboard checks (`docs/verification.md:32,75-78`). |
| **`v0.2.0`** (`code 2`) | `2026-10-22` (archive mtime `2026-10-27T08:23Z`) | `/home/jowker/Projects/ember/.tooling/streak-audit-2026-10-27/source-before.tar.gz` (1,334,579 B; SHA-256 `17e09c335307573fccfb26a98a7a91fb5a6b883ee6e1918bf7ae79946061ad88`) | Room **`v2`** (`2.json` omitted from tarball, present in `v0.2.1+`, 5 entities: +`sessions`, `task_preferences`); Backup **`v2`** (accepts `v1..v2`) | Focus sessions (`DEFAULT_FOCUS_MINUTES = 50`, per-task `1..180` configurable), optional 10-min `BREAK`, `EmberStore` (mutex + generation CAS + monotonic `elapsedRealtime` + `bootCount` + wall fallback), task Notebook (`title <= 120`, `note <= 2000`), `AlarmManager` countdown & daily reminders (+15 min single repeat, `EmberReceivers`), `DeliverySettings.kt`. 23 main `.kt`, 15 test `.kt`. | **Worked:** 71/71 tests, 0 lint errors, APK `ec2e8020...` (`docs/verification-v02.md:13,20,34`). **Failed/Fixed in review:** 5 Important bugs fixed (expiry clobbering unsaved Notebook draft, recreation replaying notification intent, midnight repeat leaking tomorrow's allowance, identical save errors locking editor, short daily note truncation at large font; `docs/verification-v02.md:39-48`). **Limits:** No physical device test (`adb devices -l` empty; `docs/verification-v02.md:69-72`). |
| **`v0.2.1`** (`code 3`) | `2026-10-27` (archive mtime `2026-10-28T00:05Z`) | `/home/jowker/Projects/ember/.tooling/next-step-2026-10-28/source-before.tar.gz` (1,345,459 B; SHA-256 `f96cb26f2f94e715f6660f56f2e62594e630e810f27b10a6f844065886d9d8c0`) | Room **`v2`** (unchanged; `1.json`, `2.json`); Backup **`v2`** | Bugfix release for missed-day streak rollover not updating visually next morning: added ViewModel receiver (`DATE_CHANGED`, `TIME_SET`, `TIMEZONE_CHANGED`, API 33+ `RECEIVER_NOT_EXPORTED`), fixed yesterday's daily note text leaking into new-day editor, cleared task form after save, fixed notification detail-to-detail Back loop (`docs/verification-v021.md:17-25,74-77`). 23 main `.kt`, 18 test `.kt`. | **Worked:** 77/77 tests, 0 lint errors, APK `c64b407b...` (`docs/verification-v021.md:33,50,67`). **Failed/Notes:** Robolectric failed to auto-grant AndroidX Core signature receiver permission (switched to version-gated native registration); persistent user-reported morning display issue could not be reproduced without phone DB (`docs/verification-v021.md:10-15,91-92`). **Limits:** Physical Infinix rollover/clock/DND unrun (`docs/verification-v021.md:109-112`). |
| **`v0.3.0`** (`code 4`) | `2026-10-28` (archive mtime `2026-11-04T15:22Z`) | `/home/jowker/Projects/ember/.tooling/growth-2026-11-04/source-before.tar.gz` (1,376,544 B; SHA-256 `59d404d738e1957a39565df2bbd25bcc98916bb051a0c99424e8e00c57c63115`) | Room **`v3`** (`1.json`–`3.json`, 6 entities: +`next_steps`); Backup **`v3`** (accepts `v1..v3`) | Added `next_steps` (`NextStepModels.kt`, `NextStep.kt`): one current 300-char Next Step per task (`UNIQUE(taskId, activeSlot)`) + immutable closed/completed history under Notebook → All activity, full-record optimistic concurrency (`current == expected`), no streak/timer side effects (`docs/verification-v03.md:5-14,51-55`). 25 main `.kt`, 20 test `.kt`. | **Worked:** 91/91 tests (including `v1->v3` and `v2->v3` SQLite migrations), 0 lint errors, APK `c701d92f...` (`docs/verification-v03.md:22,82,94`). **Failed/Notes:** `LazyColumn` offscreen history assertions required explicit `ScrollToIndex` in test harness (`docs/verification-v03.md:110-112`). **Limits:** Physical device, rotation/process death with dialog open, keyboard, TalkBack unrun (`docs/verification-v03.md:126-127`). |
| **`v0.4.0`** (`code 5`) | `2026-11-04` to `2026-11-05` (Git import `2026-11-08`) | Git commit `50d19c2` (`chore: preserve Ember 0.4 source baseline`) & `/home/jowker/Projects/ember/.tooling/workflow-2026-11-08/source-before.tar.gz` (1,445,464 B; SHA-256 `bf17343a79fe4f6f316bbf3fe29ec68748f5df6cc86501d2863cce75218c6d13`) | Room **`v4`** (`1.json`–`4.json`, 11 entities: +`outcomes`, `milestones`, `work_records`, `recall_prompts`, `recall_attempts`); Backup **`v4`** (accepts `v1..v4`) | Connected Growth: replaced root `Dashboard` + `Leaderboard` tabs with **`Today` / `Progress` / `Recall`** tabs (`TodayScreen.kt`, `ProgressScreen.kt`, `RecallScreen.kt`, `WorkScreen.kt`); added `PrepareFocus`, early-stop **Stop and save work** (`SessionCommand.Cancel` / work capture), `outcomes`, `milestones`, `work_records` (`blocker`, `independentWork`, `assistance`, `artifactUrl`, `sourceSessionId`), `recall_prompts`, `recall_attempts`. 34 main `.kt`, 23 test `.kt`. | **Worked:** 102/102 tests, 0 lint errors, APK `c750e6c6...` (`docs/verification-v04.md:5-9`). **Actually installed & used on user's Infinix X6881** (`before-0.5.0/summary.json`: 3 categories, 5 tasks, 12 completions, 4 sessions, 1 outcome, 1 milestone, 1 work_record). **Failed/Mitigated:** Initial full test suite hit **`earlyoom` SIGTERM** due to native Robolectric bitmap allocation, fixed via shared bitmap + `forkEvery = 1` (`docs/verification-v04.md:27`, `app/build.gradle.kts:59`); independent review fixed 6 draft/navigation/stale-prep defects (`docs/verification-v04.md:19,25`). |
| **`v0.5.0`** (`code 6`) | `2026-11-08` to `2026-11-15` | `/home/jowker/Projects/ember` @ `main` (`0a92fe9`) & `codex-phone-usage` @ `0a92fe9` | Room **`v5`** (`1.json`–`5.json`, 14 entities: +`usage_sources`, `usage_windows`, `usage_intervals`); Core Backup **`v4`** (excludes `usage_*`) | Git repo + GitHub Actions CI + isolated worktree/emulator harness (`scripts/ember-*`); dark navy `Theme.kt` (`#080D18`/`#101B2E`); `FocusVisuals.kt` (persisted day/night atmosphere, reduced-motion, tactile action button); `UsageStore`/`UsageRules`/`UsageBackground`/`AndroidUsageReader` (SHA-256 `episodeId`, `CoverageReason`, CAS/epoch barriers, 30d retention, 15m WorkManager); `CalendarScreen` + `DayDetailScreen` + `DayUsage`. | **Worked:** **144/144 tests across 33 suites** (`personal-production-ci-replay-2026-11-15.json:4-7`), 0 lint errors, GitHub CI `43700907176` & `43703035780` green, **same-signer in-place 0.4→0.5 update verified on physical Infinix X6881 Android 14** (`Ember-0.5.0.apk` SHA-256 `e973afa...`, populated Room `4->5` migration verified). **Scope cuts:** Separate usage JSON export & laptop collector/sync deferred by user (`docs/STATUS.md:5`). **Limits:** CI unit test Kotlin compile required `768m` metaspace override (`.github/workflows/android.yml:48-49`); locked-background end-notification, TalkBack audio, hardware keyboard, overnight WorkManager unestablished (`personal-production-physical-2026-11-15.json:57-62`). |

---

## 3. Linked Git Worktrees Audit (`/home/jowker/Projects/ember-worktrees/*`)

All five linked worktrees created during `v0.5.0` development were audited against `main` (`0a92fe9`):

| Worktree Directory | Branch | HEAD | Git Relationship to `main` (`0a92fe9`) | Audit Findings & Disposition |
|---|---|---|---|---|
| `infra-review` | `infra/worktree-ownership` | `74bebf3` | **Merged ancestor** (`git merge-base --is-ancestor 74bebf3 0a92fe9` exits `0`) | Worktree/emulator ownership script hardening (`scripts/ember-dev.py`, `scripts/tests/test_ember_dev.py`). Fully merged into `main`; superseded by `0a92fe9`. |
| `codex-data-design` | `design/major-update-data` | `5778174` | **Merged ancestor** (`git merge-base --is-ancestor 5778174 0a92fe9` exits `0`) | Data design spec (`docs/superpowers/specs/2026-11-09-major-update-data.md`). Fully merged into `main`; superseded by `0a92fe9`. |
| `codex-phone-usage` | `feature/phone-usage` | `0a92fe9` | **Identical commit** to `main` (`0a92fe9`) | Same tracked source as `main`; additionally holds untracked `.tooling/personal-production/` (user's phone backups and `verify-*` DBs) and `.tooling/deferred-laptop-2026-11-15/`. **Must remain strictly untouched.** |
| `agy-focus-visuals` | `feature/focus-visuals` | `0763015` | Diverged branch (`4` commits: `fede54a`, `234daeb`, `33bfc20`, `0763015`) | Visual focus screen work already integrated into `main` at `7f07f5b` (`FocusVisuals.kt`, `FocusVisualPreviews.kt` live in `FocusScreen.kt:16,68,71,99`). Superseded by `0a92fe9`. |
| `agy-ui-exploration` | `design/major-update-ui` | `2b97229` | Unmerged (`2` commits: `1c9ebb2`, `2b97229`) | HTML/JS/CSS prototype + `docs/design/2026-11-09-ui-decisions.md` + screenshots only; **zero Kotlin source code**. Visual reference only; not a runtime baseline candidate. |

---

## 4. Removed, Abandoned & Deferred Features

1. **Horizontally Paged `Dashboard.kt` & Root `Leaderboard.kt` Tab (`v0.4.0` replacement + dead code):**
   - In `v0.4.0`, `MainActivity.kt:158-162` and `244-248` replaced the root `Dashboard` and `Leaderboard` tabs with **`Today`** (`TodayScreen.kt`), **`Progress`** (`ProgressScreen.kt`), and **`Recall`** (`RecallScreen.kt`).
   - `Leaderboard` (`ui/Leaderboard.kt:22`) was demoted from a root tab to a secondary route navigated from `ProgressScreen` (`MainActivity.kt:208, 245`).
   - **Dead Code Verified:** `app/src/main/java/dev/toghrul/ember/ui/Dashboard.kt:43` (`fun Dashboard(...)`, 200 lines total) has **zero callers in `app/src/main/`**. Searching `Dashboard(` across `app/src/` returns only test fixture calls in `app/src/test/java/dev/toghrul/ember/UiRenderTest.kt:62,70`.
2. **Deferred Hyprland Laptop Collector Prototype (`2026-11-15`):**
   - Located in `/home/jowker/Projects/ember-worktrees/codex-phone-usage/.tooling/deferred-laptop-2026-11-15/ember_laptop.py` (256 lines) and `idle-monitor.c` (51 lines).
   - Polls `hyprctl activewindow -j` (`ember_laptop.py:171`), tracks Wayland `ext-idle-notify-v1` v2 input-idle events via C helper (`idle-monitor.c:26-44`), persists to SQLite `activity.sqlite` (`meta` + `windows` tables, `ember_laptop.py:50-54`) under `fcntl.flock` (`ember_laptop.py:46`) with 30-day pruning (`ember_laptop.py:68-82`) and metric `HYPRLAND_NONIDLE_FOREGROUND_60S_V1` (`ember_laptop.py:19`).
   - Explicitly deferred by the user on `2026-11-15` (`docs/STATUS.md:5`, `docs/releases/0.5.0.md:9`).
3. **PostgreSQL + FastAPI Sync PoC (Plan Only):**
   - Documented in `/home/jowker/Projects/ember/docs/architecture/postgresql-learning-poc.md` (83 lines).
   - Explicitly marked design-only (`line 3`: *"Status: plan only... No database, API or synchronization implementation has been created"*); specifies owner-serialized publication counter row locking (`lines 40-58`), operation receipts (`line 26`), and tombstones (`line 38`). Docker (`/var/run/docker.sock`) and native PostgreSQL were absent on host (`lines 9-10`, `docs/STATUS.md:70`).
4. **Separate Usage JSON Export (`aa521dc` → `82b8466`):**
   - Added on `2026-11-15` in commit `aa521dc` (`app/src/main/java/dev/toghrul/ember/data/UsageExport.kt` plus 2 test files) and **removed** later the same day in commit `82b8466` (`feat: add calendar insights and trim optional release scope`) as part of the user-approved `v0.5.0` scope trim (`docs/STATUS.md:5`, `docs/releases/0.5.0.md:9`).
5. **Music Integration (Never Implemented):**
   - Explicitly deferred in `docs/STATUS.md:35` (*"Music integration is deferred; the user currently starts music externally"*) and `docs/superpowers/specs/2026-11-09-major-update-data.md:5` (*"Music is deferred; external playback remains user-controlled"*). Zero Kotlin music code exists.

---

## 5. Established Architectural Decisions & Invariants

| Decision | Exact Source Citations | Rationale & Non-Negotiable Invariants |
|---|---|---|
| **Mutex + Room Transaction + Generation CAS** | `data/EmberStore.kt:39,44-48,110,120` | `EmberStore.mutate` serializes writes via `kotlinx.coroutines.sync.Mutex`, runs inside `db.withTransaction`, and triggers `EmberRuntime.reconcileLocked`. Session `Pause`/`Resume`/`Cancel`/`Expire` require matching `(id, generation, activeSlot != null)` and rotate `generation = UUID.randomUUID().toString()`. |
| **Monotonic + Boot-Count + Wall-Clock Timing** | `data/EmberStore.kt:34-35,69-70,112-117`; `domain/SessionRules.kt:3-11` | `androidClock()` captures `System.currentTimeMillis()`, `SystemClock.elapsedRealtime()`, and `Settings.Global.BOOT_COUNT`. `remainingMillis()` computes monotonic `elapsedMs - segmentElapsedMs` when `bootCount` matches, falling back to `deadlineWallMs - now.wallMs` across device reboots. |
| **Deterministic Usage Replay (`UsageRules`) & `CoverageReason`** | `domain/UsageRules.kt:22-31,34-89`; `domain/UsageModels.kt:34-41`; `data/UsageStore.kt:59-183` | `usageEpisodeId()` hashes `"ember-resumed-episode-v1\|..."` via SHA-256 (`UsageRules.kt:22-30`). `replayUsage()` tracks open `(packageName, className)` pairs, invalidates across `STARTUP`/`SHUTDOWN`, clips intervals to `readRanges`, and emits explicit `CoverageReason` (`SEED_UNKNOWN`, `REBOOT_UNKNOWN`, `CLOCK_DISCONTINUITY`, `INSTANCE_AMBIGUITY`, `OPEN_INTERVAL`, `SOURCE_REQUERY_INCOMPLETE`, etc.) — **never conflating missing/unobserved telemetry with `0`**. |
| **CAS / Epoch Barriers & 30-Day Retention (`UsageStore`)** | `data/UsageStore.kt:30-44,71-83,95-183,287-307`; `data/UsageBackground.kt:38-80` | Separates `collectionEpochId` (consent epoch) from `generation` (collector barrier). `replaceWindows()` verifies `expectedGeneration`, `expectedRevision`, `localSlot == 1`, and non-overlapping windows. `prune()` enforces 30-day rolling retention + caps (`<=10,000` windows, `<=100,000` intervals). `UsageWorker` schedules a 15-min `PeriodicWorkRequest` (`UsageBackground.kt:53`). |
| **Additive Room Migrations (`1→2→3→4→5`)** | `data/Database.kt:115-175`; `app/schemas/.../{1..5}.json` | Purely additive `CREATE TABLE` / `CREATE INDEX` transitions (`3 → 5 → 6 → 11 → 14` entities) registered in `EmberStore.kt:191-192` with zero destructive fallback. Verified against real populated user data (`before-0.5.0` v4 → `after-0.5.0-first-launch` v5). |
| **Offline Privacy (`allowBackup=false`, Zero `INTERNET`)** | `app/src/main/AndroidManifest.xml:4-12`; `data/Backup.kt:29-50` | `android:allowBackup="false"`, `fullBackupContent="false"`, `dataExtractionRules="@xml/data_extraction_rules"`. Only permissions in `v0.5.0` are `PACKAGE_USAGE_STATS`, `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, `VIBRATE`. Zero `INTERNET` permission across `v0.1.0`–`v0.5.0`. |

---

## 6. Known Bugs, Regressions & V1.1 Gaps

1. **Mandatory 50-Minute Focus Default & `1..180` Minute Cap (Blocks R4):**
   - `domain/SessionModels.kt:7,23,44` hardcodes `const val DEFAULT_FOCUS_MINUTES = 50`.
   - `MainActivity.kt:125` starts focus immediately using `state.preferences.firstOrNull { it.taskId == task.id }?.focusMinutes ?: DEFAULT_FOCUS_MINUTES` without a start-time duration picker, open-ended stopwatch, or retroactive manual session log mode.
   - `ui/DeliverySettings.kt:76,82-85,97-98` restricts duration editing to Task Detail (`1..180` min) via `SessionModels.kt:55` (`validateFocusMinutes(minutes): require(minutes in 1..180)`).
   - `data/Backup.kt:82` enforces `require(it.durationMs in 60000L..10800000L && it.remainingMs in 0..it.durationMs)`, rejecting sessions `<1 min` or `>180 min`.
2. **Absence of Active vs. Break / Interruption Interval Logging (Blocks R4):**
   - `domain/SessionModels.kt:18-36` (`SessionRecord`) stores only `durationMs`, `remainingMs`, `startedAtMs`, `segmentElapsedMs`, and `endedAtMs`.
   - As documented in `docs/superpowers/specs/2026-11-09-major-update-data.md:22`, `endedAtMs - startedAtMs` includes pauses and delayed reconciliation; net active focus vs. break/interruption intervals cannot be reconstructed.
   - Missing V1.1 fields/tables: `expectedDurationMs`, `activeDurationMs`, `breakDurationMs`, `interruptionCount`, `difficultyRating`, `focusRating`, `startingEnergy`, `endingEnergy`, `outcome`, `hybridGoalTag`, and `session_intervals`.
3. **Single `activeSlot` vs. Multi-Session & Task-Completion Decoupling (R4 / R5):**
   - `SessionModels.kt:15` defines `Index(value = ["activeSlot"], unique = true)`, allowing at most one live timer (`RUNNING`/`PAUSED`) globally (`EmberStore.kt:61-62`, `MainActivity.kt:255-258`).
   - While `SessionRecord` already allows `0..N` historical sessions per task and `SessionCommand.Review` (`EmberStore.kt:91-101`) keeps `completeToday` decoupled from session completion, retroactive/manual session logging must ensure `activeSlot = null` so it never collides with an active live timer.
4. **Dead Code & Test Harness Fragility:**
   - `ui/Dashboard.kt` (200 lines) is dead production UI code referenced only by `UiRenderTest.kt:62,70`.
   - Robolectric tests previously hit `earlyoom` SIGTERM in `v0.4.0` (mitigated via shared bitmap + `maxHeapSize = "384m"; maxParallelForks = 1; forkEvery = 1` in `app/build.gradle.kts:59`), Kotlin unit-test compilation OOMs under `MaxMetaspaceSize=384m` on clean runners (`gradle.properties:1` vs `768m` in `.github/workflows/android.yml:49` and `.tooling/main-integration/ci-failed.log`), and animated backdrop CPU spin in `GrowthFlowTest` (mitigated in `4c6b777` via `ANIMATOR_DURATION_SCALE = 0f` in `GrowthFlowTest.kt:37` and `UiRenderTest.kt:41`).
5. **Physical-Device Verification Limits (`docs/workflow/personal-production-physical-2026-11-15.json:57-62`):**
   - Continuous locked-background end-notification delivery is *not established* (`onResume` fired immediately before 1-min session finalization).
   - TalkBack audio output, physical hardware keyboard, overnight 15-min OEM WorkManager firing, and non-Infinix/API 26/API 35 physical devices remain unverified.
6. **Absent V1.1 Capabilities (R5, R6, R7):**
   - **R5:** No `INTERNET` permission, Google Tasks OAuth/`tasks.readonly` REST client, `externalTaskId` deduplication, task `priority`/`dueDate`, or manual available-time entry.
   - **R6:** No session-window correlation over `UsageStore`/`usage_intervals` (foreground phone-usage exposure/pickups bounded by screen state during recorded sessions).
   - **R7:** No 10-dimension descriptive analytics engine, 30+14d experiment tracker, next-task recommender, or unified full-user-data export & verified deletion workflow (`Backup.kt` excludes `usage_*`; `UsageStore.clearUsage` clears only `usage_*`).

---

## 7. Reusable Components Inventory

- **Domain & Core Persistence:**
  - `domain/Statistics.kt:5-33` & `domain/Models.kt:6-41` — pure local-date streak calculation (`statistics()`, `rankTasks()`) and `CategoryRecord`/`TaskRecord`/`CompletionRecord`.
  - `data/EmberStore.kt:34-195` & `domain/SessionRules.kt:3-23` — Mutex + Room transaction serialization, monotonic+boot+wall clock model, CAS generation tokens, optimistic Note/NextStep concurrency.
  - `data/Database.kt:115-175` & `data/Backup.kt:13-113` — additive migration chain (`1→2→3→4→5`) and strict schema-validated JSON import/export (`v1..v4`, 8 MB cap).
- **Phone Usage Pipeline (Directly Reusable for R6 / S5):**
  - `domain/UsageModels.kt:7-53`, `domain/UsageRules.kt:5-89`, `data/UsageStore.kt:13-351`, `data/UsageBackground.kt:15-80`, `data/AndroidUsageReader.kt:5-83` — complete `UsageStatsManager` replay, SHA-256 `episodeId`, `CoverageReason`, CAS/epoch barriers, 30-day retention, and 15-min WorkManager collector.
- **UI & Tooling:**
  - `ui/Theme.kt:11-56` (dark navy tokens `#080D18`/`#101B2E`), `ui/focus/FocusVisuals.kt:1-529` (day/night atmosphere, `rememberFocusMotionEnabled()`, keyboard focus), `ui/CalendarScreen.kt:27-203`, `ui/DayDetailScreen.kt:21-94`, `ui/UsageSummary.kt:19-58`.
  - `scripts/ember-{setup,studio,emulator,dev.py}` & `.github/workflows/android.yml` — worktree-isolated emulator lifecycle + single-worker CI.

---

## 8. Room Schemas (`1.json`–`5.json`), Historical User Data & Verified SHA-256 Baseline Manifest

### 8.1 Room Schema Snapshots (`app/schemas/dev.toghrul.ember.data.EmberDatabase/{1..5}.json`)

| Version | `identityHash` | Total Tables | Tables Added | New Indices (`[UNIQUE]`) | Foreign Keys Added (`onDelete`) |
|---:|---|---:|---|---|---|
| `1` | `3f42c61fef1ae79d2905e5b67cfd4ba5` | 3 | `categories`, `tasks`, `completions` | `index_categories_name` (`categories.name`, **UNIQUE**); `index_tasks_categoryId` (`tasks.categoryId`) | `tasks.categoryId → categories.id` (`NO ACTION`); `completions.taskId → tasks.id` (`CASCADE`) |
| `2` | `5a635788f04f07c02170a7d9b3ca80de` | 5 | `sessions`, `task_preferences` | `index_sessions_taskId` (`sessions.taskId`); `index_sessions_activeSlot` (`sessions.activeSlot`, **UNIQUE**) | `sessions.taskId → tasks.id` (`CASCADE`); `task_preferences.taskId → tasks.id` (`CASCADE`) |
| `3` | `a8edbebdc51ad557a2f41be5bd0926c7` | 6 | `next_steps` | `index_next_steps_taskId` (`next_steps.taskId`); `index_next_steps_taskId_activeSlot` (`next_steps.(taskId, activeSlot)`, **UNIQUE**) | `next_steps.taskId → tasks.id` (`CASCADE`) |
| `4` | `a5abab42101fef52b007d942b5b3b721` | 11 | `outcomes`, `milestones`, `work_records`, `recall_prompts`, `recall_attempts` | `index_outcomes_taskId_activeSlot` (**UNIQUE**); `index_milestones_outcomeId_currentSlot` (**UNIQUE**); `index_work_records_milestoneId`; `index_work_records_sourceSessionId`; `index_recall_prompts_sourceSessionId`; `index_recall_attempts_promptId` | `outcomes.taskId → tasks.id` (`CASCADE`); `milestones.outcomeId → outcomes.id` (`CASCADE`); `work_records.sessionId → sessions.id` (`CASCADE`), `milestoneId → milestones.id` (`NO ACTION`), `sourceSessionId → sessions.id` (`NO ACTION`); `recall_prompts.sourceSessionId → sessions.id` (`CASCADE`); `recall_attempts.promptId → recall_prompts.id` (`CASCADE`) |
| `5` | `f1e88ff8e977a18117106e86b0c5032f` | 14 | `usage_sources`, `usage_windows`, `usage_intervals` | `index_usage_sources_localSlot` (`usage_sources.localSlot`, **UNIQUE**); `index_usage_windows_deviceId_effectiveStartMs`; `index_usage_intervals_deviceId_collectionEpochId_windowStartMs`; `index_usage_intervals_deviceId_startMs` | `usage_windows.deviceId → usage_sources.deviceId` (`CASCADE`); `usage_intervals.(deviceId, collectionEpochId, windowStartMs) → usage_windows.(deviceId, collectionEpochId, windowStartMs)` (`CASCADE`) |

#### Exact Column-Level Table Definitions (`1.json`–`5.json`)

| Table | Introduced | Primary Key | Exact Column List | Foreign Keys | Indices (`[UNIQUE]`) |
|---|---:|---|---|---|---|
| `categories` | v1 | `id` | `id` (TEXT NN), `name` (TEXT NN `COLLATE NOCASE`) | — | `index_categories_name` (`name`) **[UNIQUE]** |
| `tasks` | v1 | `id` | `id` (TEXT NN), `name` (TEXT NN), `description` (TEXT NN), `categoryId` (TEXT NULL), `createdAt` (INTEGER NN), `icon` (INTEGER NN), `accent` (INTEGER NN), `archived` (INTEGER NN) | `categoryId → categories.id` (`NO ACTION`) | `index_tasks_categoryId` (`categoryId`) |
| `completions` | v1 | `(taskId, date)` | `taskId` (TEXT NN), `date` (TEXT NN), `zone` (TEXT NN), `note` (TEXT NN) | `taskId → tasks.id` (`CASCADE`) | — |
| `sessions` | v2 | `id` | `id` (TEXT NN), `taskId` (TEXT NN), `status` (TEXT NN), `kind` (TEXT NN), `durationMs` (INTEGER NN), `remainingMs` (INTEGER NN), `startedAtMs` (INTEGER NN), `segmentElapsedMs` (INTEGER NULL), `bootCount` (INTEGER NN), `deadlineWallMs` (INTEGER NULL), `endedAtMs` (INTEGER NULL), `title` (TEXT NN), `note` (TEXT NN), `generation` (TEXT NN), `activeSlot` (INTEGER NULL), `reviewed` (INTEGER NN), `alertClaimed` (INTEGER NN) | `taskId → tasks.id` (`CASCADE`) | `index_sessions_taskId` (`taskId`); `index_sessions_activeSlot` (`activeSlot`) **[UNIQUE]** |
| `task_preferences` | v2 | `taskId` | `taskId` (TEXT NN), `focusMinutes` (INTEGER NN), `reminderMinuteOfDay` (INTEGER NULL), `reminderEnabled` (INTEGER NN), `revision` (TEXT NN), `nextReminderAtMs` (INTEGER NULL), `followUpAtMs` (INTEGER NULL), `deliveryDate` (TEXT NULL), `deliveredCount` (INTEGER NN), `suppressedDate` (TEXT NULL) | `taskId → tasks.id` (`CASCADE`) | — |
| `next_steps` | v3 | `id` | `id` (TEXT NN), `taskId` (TEXT NN), `text` (TEXT NN), `createdAtMs` (INTEGER NN), `closedAtMs` (INTEGER NULL), `completed` (INTEGER NN), `activeSlot` (INTEGER NULL) | `taskId → tasks.id` (`CASCADE`) | `index_next_steps_taskId` (`taskId`); `index_next_steps_taskId_activeSlot` (`taskId, activeSlot`) **[UNIQUE]** |
| `outcomes` | v4 | `id` | `id` (TEXT NN), `taskId` (TEXT NN), `title` (TEXT NN), `activeSlot` (INTEGER NULL), `completed` (INTEGER NN), `archived` (INTEGER NN) | `taskId → tasks.id` (`CASCADE`) | `index_outcomes_taskId_activeSlot` (`taskId, activeSlot`) **[UNIQUE]** |
| `milestones` | v4 | `id` | `id` (TEXT NN), `outcomeId` (TEXT NN), `title` (TEXT NN), `finishCondition` (TEXT NN), `position` (INTEGER NN), `completed` (INTEGER NN), `currentSlot` (INTEGER NULL), `archived` (INTEGER NN) | `outcomeId → outcomes.id` (`CASCADE`) | `index_milestones_outcomeId_currentSlot` (`outcomeId, currentSlot`) **[UNIQUE]** |
| `work_records` | v4 | `sessionId` | `sessionId` (TEXT NN), `milestoneId` (TEXT NULL), `firstStep` (TEXT NN), `expectedResult` (TEXT NN), `blocker` (TEXT NN), `independentWork` (TEXT NN), `assistance` (TEXT NN), `artifactUrl` (TEXT NN), `sourceSessionId` (TEXT NULL), `savedAtMs` (INTEGER NULL), `revision` (TEXT NN) | `sessionId → sessions.id` (`CASCADE`); `milestoneId → milestones.id` (`NO ACTION`); `sourceSessionId → sessions.id` (`NO ACTION`) | `index_work_records_milestoneId` (`milestoneId`); `index_work_records_sourceSessionId` (`sourceSessionId`) |
| `recall_prompts` | v4 | `id` | `id` (TEXT NN), `sourceSessionId` (TEXT NN), `question` (TEXT NN), `reference` (TEXT NN), `nextDate` (TEXT NULL), `archived` (INTEGER NN), `revision` (TEXT NN) | `sourceSessionId → sessions.id` (`CASCADE`) | `index_recall_prompts_sourceSessionId` (`sourceSessionId`) |
| `recall_attempts` | v4 | `id` | `id` (TEXT NN), `promptId` (TEXT NN), `question` (TEXT NN), `reference` (TEXT NN), `answer` (TEXT NN), `mental` (INTEGER NN), `assessment` (TEXT NN), `reviewedAtMs` (INTEGER NN) | `promptId → recall_prompts.id` (`CASCADE`) | `index_recall_attempts_promptId` (`promptId`) |
| `usage_sources` | v5 | `deviceId` | `deviceId` (TEXT NN), `displayName` (TEXT NN), `kind` (TEXT NN), `collectorId` (TEXT NN), `metricId` (TEXT NN), `localSlot` (INTEGER NULL), `generation` (INTEGER NN), `revision` (INTEGER NN), `collectionEpochId` (TEXT NN), `enabled` (INTEGER NN), `consentStartMs` (INTEGER NN), `readFloorMs` (INTEGER NN), `awaitingAccess` (INTEGER NN), `hasObservedAccess` (INTEGER NN), `retainedFromMs` (INTEGER NN), `processedThroughMs` (INTEGER NULL), `frontierJson` (TEXT NULL), `lastSuccessfulReadAtMs` (INTEGER NULL), `lastCheckedAtMs` (INTEGER NULL), `lastBootCount` (INTEGER NULL), `lastWallMs` (INTEGER NULL), `lastElapsedMs` (INTEGER NULL), `lastProblem` (TEXT NULL), `provisionalFloorMs` (INTEGER NN), `replayResetReason` (TEXT NULL) | — | `index_usage_sources_localSlot` (`localSlot`) **[UNIQUE]** |
| `usage_windows` | v5 | `(deviceId, collectionEpochId, windowStartMs)` | `deviceId` (TEXT NN), `collectionEpochId` (TEXT NN), `windowStartMs` (INTEGER NN), `effectiveStartMs` (INTEGER NN), `effectiveEndMs` (INTEGER NN), `capturedAtMs` (INTEGER NN), `checkedAtMs` (INTEGER NN), `sourceRevision` (INTEGER NN), `generation` (INTEGER NN), `algorithmVersion` (INTEGER NN), `metadataJson` (TEXT NN) | `deviceId → usage_sources.deviceId` (`CASCADE`) | `index_usage_windows_deviceId_effectiveStartMs` (`deviceId, effectiveStartMs`) |
| `usage_intervals` | v5 | `(deviceId, collectionEpochId, windowStartMs, episodeId, startMs, endMs)` | `deviceId` (TEXT NN), `collectionEpochId` (TEXT NN), `windowStartMs` (INTEGER NN), `episodeId` (TEXT NN), `startMs` (INTEGER NN), `endMs` (INTEGER NN), `packageName` (TEXT NN), `provisional` (INTEGER NN) | `(deviceId, collectionEpochId, windowStartMs) → usage_windows.(deviceId, collectionEpochId, windowStartMs)` (`CASCADE`) | `index_usage_intervals_deviceId_collectionEpochId_windowStartMs`; `index_usage_intervals_deviceId_startMs` |

### 8.2 Historical User Data (`before-0.5.0` vs. `after-0.5.0-first-launch`)

Both snapshots under `/home/jowker/Projects/ember-worktrees/codex-phone-usage/.tooling/personal-production/` were inspected exclusively using `sqlite3.connect("file:...?immutable=1", uri=True)` (and all 6 `verify-*` DBs pass `PRAGMA integrity_check = ok`, `user_version = 5`, `identity_hash = f1e88ff8e977a18117106e86b0c5032f`):

| Check / Table | `before-0.5.0/data/databases/ember.db` | `after-0.5.0-first-launch/data/databases/ember.db` | `summary.json` Match & Notes |
|---|---|---|---|
| `PRAGMA integrity_check` | `ok` | `ok` | Both clean |
| `PRAGMA user_version` | `4` | `5` | Room `4 → 5` migration applied |
| `room_master_table` (`id=42`) | `a5abab42101fef52b007d942b5b3b721` | `f1e88ff8e977a18117106e86b0c5032f` | Exact match to `4.json` and `5.json` |
| `categories` | **3** rows (`sha256: ad049c20...`) | **3** rows (identical hash) | `true` |
| `tasks` | **5** rows (`2026-10-21`–`2026-10-26`, 4 categorized, 0 archived) | **5** rows (identical hash `7a40dcb4...`) | `true` |
| `completions` | **12** rows (`2026-10-22`–`2026-10-25`, all `Asia/Baku`) | **12** rows (identical hash `db2b8c36...`) | `true` |
| `sessions` | **4** rows (2 `FINISHED`, 2 `CANCELLED`; all `FOCUS`, `3000000` ms [50 min]; `reviewed=1`, `activeSlot=NULL`) | **4** rows (identical hash `8cdd8d55...`) | `true` |
| `task_preferences` | **5** rows (all `focusMinutes=50`; 3 `reminderEnabled=1`; `sha256: 0a8349c7...`) | **5** rows (`sha256: e7c4872c...`) | `false` — per `production-migration-comparison.json`, 1 row's derived `nextReminderAtMs` (`reminderMinuteOfDay=550`) rolled `+86,400,000 ms` from `2026-11-15 09:10 +04` to `2026-11-16 09:10 +04` on first launch reconciliation; all user-set preferences preserved identically. |
| `next_steps` | **0** rows | **0** rows | `true` |
| `outcomes` | **1** row (`activeSlot=NULL`, `completed=0`, `archived=1`) | **1** row | `true` |
| `milestones` | **1** row (`position=0`, `completed=0`, `currentSlot=NULL`, `archived=0`) | **1** row | `true` |
| `work_records` | **1** row (on 1 `CANCELLED` session, `milestoneId` set, `sourceSessionId=NULL`, `savedAtMs=NULL`) | **1** row | `true` |
| `recall_prompts` / `recall_attempts` | **0** / **0** rows | **0** / **0** rows | `true` |
| `usage_sources` | *(absent in v4)* | **1** row | Initialized via `PhoneUsageRuntime.get()` → `UsageStore.ensureLocal()` + `maintainRetention()` |
| `usage_windows` / `usage_intervals` | *(absent in v4)* | **0** / **0** rows | Collection disabled (`enabled=0`) |

**Survey #2 Corrections (Independently Verified):**
1. **`after-0.5.0-first-launch/app-data.tar` SHA-256:** Exact hash is `a7483a7e134a73396f52b6476b106c75458a5f1eef51cc7baf25fc2f56383db5` (matching `after-0.5.0-first-launch/summary.json`; earlier Survey #2 / `PROJECT.md` draft had a character-drop typo `...c503a5f1eef...383db`).
2. **`usage_sources` Column Mapping:** In `after-0.5.0-first-launch/data/databases/ember.db`, the single row has `deviceId='36edc2ce-5867-4827-b5e2-d887f9572f9c'` (matching `shared_prefs/phone_usage.xml`), `displayName='This phone'`, `kind='PHONE'`, `collectorId='ANDROID_USAGE_EVENTS_V1'`, `metricId='ANDROID_RESUMED_ESTIMATE_V1'`, `localSlot=1`, `generation=0`, `revision=1`, `collectionEpochId='none'`, `enabled=0`, `retainedFromMs=1792141200000`, `processedThroughMs=1792141200000`, and `NULL` nullable tracking fields (correcting Survey #2's one-column shift).

### 8.3 Verified SHA-256 Baseline Manifest & Sidecar State

#### Pre-Git Source Tarballs (`/home/jowker/Projects/ember/`)
| Relative Path | Size (B) | Mtime (`+0400`) | Verified SHA-256 |
|---|---:|---|---|
| `.superpowers/ember-v02/baseline-source.tar.gz` | 23,009 | `2026-10-22 18:46:02` | `204db1894d7fb795b63fc7cce623270bbabf5ceef62c1abc357c6b40020cab95` |
| `.tooling/streak-audit-2026-10-27/source-before.tar.gz` | 1,334,579 | `2026-10-27 08:23:40` | `17e09c335307573fccfb26a98a7a91fb5a6b883ee6e1918bf7ae79946061ad88` |
| `.tooling/next-step-2026-10-28/source-before.tar.gz` | 1,345,459 | `2026-10-28 00:05:09` | `f96cb26f2f94e715f6660f56f2e62594e630e810f27b10a6f844065886d9d8c0` |
| `.tooling/growth-2026-11-04/source-before.tar.gz` | 1,376,544 | `2026-11-04 15:22:14` | `59d404d738e1957a39565df2bbd25bcc98916bb051a0c99424e8e00c57c63115` |
| `.tooling/workflow-2026-11-08/source-before.tar.gz` | 1,445,464 | `2026-11-08 17:06:50` | `bf17343a79fe4f6f316bbf3fe29ec68748f5df6cc86501d2863cce75218c6d13` |

#### Personal Production Snapshots (`/home/jowker/Projects/ember-worktrees/codex-phone-usage/.tooling/personal-production/`)
| Relative Path | Size (B) | Mtime (`+0400`) | Verified SHA-256 |
|---|---:|---|---|
| `before-0.5.0/data/databases/ember.db` | 163,840 | `2026-11-15 13:35:54` | `bced615eedcd765516bc7a05ba796f9bda750fbfe0362a4de8f541c00b313bb3` |
| `before-0.5.0/app-data.tar` | 605,696 | `2026-11-15 13:35:48` | `d9ca1bb2b2f2f1d59b10b54f90c64f4ae6d6b280d0b305e7a8bdcb9ad86872fc` |
| `before-0.5.0/original.apk` *(matches `ember/dist/ember-debug.apk`)* | 11,300,167 | `2026-11-15 13:35:50` | `c750e6c6c514c7601e113d6d8be82b28453d5698816d7913ef913f2f8dfd5288` |
| `before-0.5.0/data/files/profileInstalled` | 24 | `2026-11-15 13:35:48` | `b4d2c2c49b749adbcefe5bad8b27dad8e92dc6d07a16ac5a81a9ec3bbbcf8e35` |
| `after-0.5.0-first-launch/data/databases/ember.db` | 208,896 | `2026-11-15 13:58:54` | `eeb15390d90d6d923977eaebd3c31972c940845fdb09a12d9fdc745858444db8` |
| `after-0.5.0-first-launch/app-data.tar` | 448,000 | `2026-11-15 13:58:54` | `a7483a7e134a73396f52b6476b106c75458a5f1eef51cc7baf25fc2f56383db5` |
| `after-0.5.0-first-launch/data/shared_prefs/phone_usage.xml` | 142 | `2026-11-15 13:58:54` | `411a900c40c50e2fa32c3ace7c52a6303aeea7c73896ba4de8e4cc766d638af0` |
| `after-0.5.0-first-launch/data/no_backup/androidx.work.workdb` | 4,096 | `2026-11-15 13:58:54` | `02ad2d899ff4fa8912c87222bd17f0c33c91ce3eeb16882070e7994c35dcafd7` |
| `after-0.5.0-first-launch/data/no_backup/androidx.work.workdb-wal` | 127,752 | `2026-11-15 13:58:54` | `f54e1506e0554e1de82fea78745146d628e6457f83ef6e614b10078eab31d325` |
| `after-0.5.0-first-launch/data/no_backup/androidx.work.workdb-shm` | 32,768 | `2026-11-15 13:58:54` | `ebeb84a8d87017f8a48a0520fbc9caaf9f070445e986aa7fb8d170f6eb60bc10` |
| `after-0.5.0-first-launch/data/files/profileInstalled` | 24 | `2026-11-15 13:58:54` | `473aa3b049676f2c596b850550408195ab6b6b4091a6891e64b2afe312448839` |
| `installed-0.5.0.apk` | 11,941,017 | `2026-11-15 14:16:33` | `e973afa11d41fcc36f04467a41776ea2bb92759f583b5788362672794479993a` |
| `synthetic-core-backup.json` | 2,309 | `2026-11-15 14:07:17` | `831a1297448a453d86ccdfd18c308becd99f0ae123a4c044e39f26b0da29f96a` |

#### Synthetic `verify-*` DBs (`personal-production/`, all `user_version = 5`)
- `verify-after-notebook/data/databases/ember.db`: `0ed55933abdda738f4092d511238fc8157404ea1e0df197b7d9afce1cc327160` (`208,896` B)
- `verify-deleted-history/data/databases/ember.db`: `e1810fc6236d5c71e1740b78cbcd1098c2b2ddbbf22c0cc61fb2f049a9fc5ac8` (`208,896` B)
- `verify-locked-alarm-result/data/databases/ember.db`: `8e4d45cb319328fe5a6001baa5f2e5f3e6ff23160024bafaf2532ce6c9249e7d` (`208,896` B)
- `verify-rejected-core/data/databases/ember.db`: `d31313e327f44c30f24cfe627520e0abfc32537d4cdda509843024c78a7e7b78` (`208,896` B)
- `verify-restored-core/data/databases/ember.db`: `d31313e327f44c30f24cfe627520e0abfc32537d4cdda509843024c78a7e7b78` (`208,896` B)
- `verify-stopped-history/data/databases/ember.db`: `0f355281e0897075d4c66039625b8f85b6032451e97bf8af054ade0e75974de5` (`208,896` B)

#### WAL/SHM Sidecar Baseline State (Important for Future S8 Audits)
1. **Survey #2 (`2026-11-28 10:36/10:37 +0400`) sidecars on `ember.db`:** Created before `?immutable=1` enforcement was active, present in 5 directories (`before-0.5.0`, `after-0.5.0-first-launch`, `verify-after-notebook`, `verify-restored-core`, `verify-locked-alarm-result`) and absent in 3 (`verify-deleted-history`, `verify-rejected-core`, `verify-stopped-history`). All 5 `ember.db-wal` files are `0` B (`e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855`); all 5 `ember.db-shm` files are `32,768` B (`fd4c9fda9cd3f9ae7c962b0ddf37232294d55580e1aa165aa06129b8549389eb`). All 8 primary `ember.db` files retain their `2026-11-15` mtimes and hashes, and original pre-checkpoint WALs (`403,792` B and `32,992` B) remain preserved inside `before-0.5.0/app-data.tar` and `after-0.5.0-first-launch/app-data.tar`.
2. **Original `2026-11-15` WorkManager sidecars:** `androidx.work.workdb-wal` and `-shm` exist with original `2026-11-15` timestamps in `after-0.5.0-first-launch`, `verify-after-notebook`, `verify-locked-alarm-result`, `verify-rejected-core`, and `verify-restored-core` (`verify-deleted-history` and `verify-stopped-history` contain checkpointed `106,496` B `androidx.work.workdb` files without sidecars).

### 8.4 Sandbox Masking Caveat (`~/Downloads` and `~/Documents`)

Inside the execution container, `/home/jowker/Downloads` and `/home/jowker/Documents` are mounted as empty `tmpfs` overlays (`df -T` reports `tmpfs`, `4,012,048` 1K-blocks, `4` used). Consequently:
- Host-only files referenced in Ember docs (`~/Downloads/Ember-0.5.0.apk`, `~/Documents/Library/Obsidian`) are inaccessible from sandboxed shell commands; APK hashes cited in Section 2 come from `docs/verification*.md` and `docs/workflow/personal-production-delivery-2026-11-15.json`.
- `/home/jowker/Documents/ember_v1_1_ui_design_references.md` was verified via `read_file` against its 120-line mirror and copied verbatim to `docs/UI_DESIGN_REFERENCES.md`.
