# Ember V1.1 Verification Run Log

> Append-only chronological record of builds, tests, lint checks, and integrity audits. Legacy `progress.md` at repo root remains untouched as `v0.1`–`v0.2` history.

---

## 2026-11-28 — Sprint S0 (M1.A: Historical Archaeology & Isolated Workspace)
- **Checkpoint:** `4376a09` (`docs(s0): add UI design references and historical archaeology baseline`)
- **Action:** Cloned `/home/jowker/Projects/ember` (`0a92fe9`) to `/home/jowker/Projects/ember-v1.1` (`v1.1/main`); audited all 4 pre-0.5.0 versions, `v0.5.0`, and 5 worktrees; copied `docs/UI_DESIGN_REFERENCES.md`; verified originals SHA-256s (`bced615e...`, `eeb15390...`).
- **Baseline Reference (`v0.5.0` CI replay `docs/workflow/personal-production-ci-replay-2026-11-15.json`):** `144` tests across `33` suites, `0` failures, `0` errors.

## 2026-11-28 — Sprint S1 (M1.B: Research Validation & Requirements)
- **Checkpoints:** `30db084`, `f553d44`, `cd1c9c2`
- **Action:** Authored 6 research documents in `docs/research/` (`research-foundations.md`, `research-questions.md`, `experiment-protocol.md`, `statistical-analysis-plan.md`, `privacy-and-limitations.md`, `supervisor-approval.md`) and `docs/specs/v1.1-requirements.md` (`R1`–`R7`, `AC-1`–`AC-13`).

## 2026-11-28 — Sprint S2 (M1.C: Room v6, Backup v5, Sanitized Fixtures, Architecture & Harness)
- **Sanitized `?immutable=1` Fixture Generation & Leak Audit:**
  - Command: Python `sqlite3.connect("file:...?immutable=1", uri=True)` + deterministic UUIDv5 map + `PRAGMA journal_mode = DELETE; VACUUM;` + raw-byte token scan.
  - Result: `before_0_5_0_v4_sanitized.db` (`user_version = 4`, `room_master_table = a5abab42101fef52b007d942b5b3b721`, row counts `categories=3, tasks=5, completions=12, sessions=4, task_preferences=5, next_steps=0, outcomes=1, milestones=1, work_records=1, recall_prompts=0, recall_attempts=0`), `after_0_5_0_v5_sanitized.db` (`user_version = 5`, `room_master_table = f1e88ff8e977a18117106e86b0c5032f`, `+usage_sources=1, usage_windows=0, usage_intervals=0`), `PRAGMA integrity_check == ok`, `PRAGMA foreign_key_check == []`, `0` leaked personal tokens.
- **Room `6.json` Schema Inspection:**
  - File: `app/schemas/dev.toghrul.ember.data.EmberDatabase/6.json`
  - Result: `version = 6`, `identityHash = 565f7f91962de5ce781491d8935c1987`, `20` tables, zero missing-FK-index warnings.
- **Python Helper Unit Suite:**
  - Command: `python3 -B -m unittest discover -s scripts/tests -v`
  - Result: **14 tests ran in 0.099s — OK** (`0` failures, `0` errors).
- **Android Unit/Robolectric Tests, Lint & Debug Build:**
  - Command: `./gradlew testDebugUnitTest lintDebug assembleDebug --offline --no-daemon --max-workers=1` (with writable `GRADLE_USER_HOME` + `GRADLE_RO_DEP_CACHE=/home/jowker/.gradle/caches` under `.gradle/ember-build.lock`)
  - Result: **BUILD SUCCESSFUL** (`exit 0`, 10m 25s).
    - `testDebugUnitTest`: **193 tests across 42 suites — 0 failures, 0 errors, 0 skipped** (`MigrationTest`, `UsageMigrationTest`, `SanitizedFixtureMigrationTest`, `BackupV5Test`, `BackupTest`, `GrowthBackupTest`, `NextStepBackupTest`, `SessionBackupTest`, and all baseline suites).
    - `lintDebug`: **0 errors** (`13` warnings, `1` informational; report at `app/build/reports/lint-results-debug.html`).
    - `assembleDebug`: **APK generated** at `app/build/outputs/apk/debug/app-debug.apk` (`12,401,255` bytes).
- **Originals Immutability Check:**
  - `sha256sum` verified unchanged: `before-0.5.0/data/databases/ember.db` = `bced615eedcd765516bc7a05ba796f9bda750fbfe0362a4de8f541c00b313bb3`, `after-0.5.0-first-launch/data/databases/ember.db` = `eeb15390d90d6d923977eaebd3c31972c940845fdb09a12d9fdc745858444db8`.
  - `git -C /home/jowker/Projects/ember status --short`: clean (empty).

## 2026-11-28 (20:14–20:16 +04:00) — Graceful Quota-Preservation Pause
- **Action:** User ordered temporary execution pause to preserve remaining Gemini weekly quota. Terminated Teamwork tree rooted at `86b3c149-ebbd-450c-86ea-763c6c2157de` (stopping Sentinel `task-37`/`task-38`, Project Orchestrator `b547607e`, `sub_orch_m1` `94b9f93e`, `sub_orch_m1c` `757e5559`, `sub_orch_e2e` `c0aef98e`, and `auditor_3` `fb41d918`).
- **Pre-Pause Verification Snapshot (`M1.C` commits `f906a7a`, `8cbc47b`):** `4/5` verifiers complete (`challenger_1` APPROVE, `reviewer_1` APPROVE, `reviewer_2b` APPROVE, `challenger_2b` PASS w/ 2 low-sev observations written at `20:15 +04:00`); `auditor_3` (`fb41d918`) paused in Phase 4b after completing Phases 1–4a (`24/24` originals SHA-256 match, `14/14` Python tests OK).
- **Post-Pause Verification:** Confirmed `0` active subagents, `0` background/cron tasks, `0` running Gradle/Kotlinc/Ember processes. `HEAD` preserved untouched at `8cbc47b`, untracked sibling `e2e/` preserved, and resume instructions written to `harness/RESUME_CHECKPOINT.md`.

## 2026-11-28 (22:40–23:05 +04:00) — Gate A closure (Claude Code)
- **Originals:** both production DB SHA-256 unchanged (`bced615e...`, `eeb15390...`); `/home/jowker/Projects/ember` at `0a92fe9`, `git status` clean.
- **Python:** `python3 -B -m unittest discover -s scripts/tests` — 14/14 OK.
- **Baseline:** `./gradlew testDebugUnitTest lintDebug assembleDebug --offline --no-daemon --max-workers=1` — BUILD SUCCESSFUL (7m47s); 193 tests / 42 suites, 0 failures (test XML timestamps from this run); lint 0 errors, 13 warnings; debug APK built.
- **Forensic Phase 4b:** `MigrationTest`, `UsageMigrationTest`, `SanitizedFixtureMigrationTest`, `BackupV5Test` pass inside the run above. `MIGRATION_5_6` reviewed: only `ADD COLUMN` / `CREATE`, one backfill `UPDATE` of the new `activeDurationMs` on terminal rows; registered at the single `databaseBuilder` site.
- **S2 low-severity notes:** (1) doc status mismatch — fixed by this update. (2) secret-pattern scan limited to `syncStates` — accepted: task and list titles are user text and pattern rejection could refuse legitimate backups; revisit with S4 sync.
- **E2E:** `bash e2e/run_e2e.sh --tier all` — verdict FAIL (expected before S3–S7). Gradle 31 pass / 93 fail / 0 skip; Python contracts 26 pass / 3 fail (future `docs/integration`, `docs/analytics`, Google Tasks source); suite invariants PASS.
- **E2E test defect found, not fixed:** see KNOWN_ISSUES §4.
- **Gate:** S2 / M1.C **PASS**.

## 2026-11-28 (23:05–23:46 +04:00) — S3 and preview 1.1.0-alpha1 (Claude Code)
- **S3:** countdown / stopwatch / manual log, `session_intervals` recording (break vs interruption), early finish, 1–1440 min, optional check-in (`NULL` when skipped), countdown expiry ends at deadline.
- **Tests:** `testDebugUnitTest` — 203 tests, 0 failures (10 new in `FlexibleSessionTest`). `lintDebug` — 0 errors, 13 warnings.
- **Build:** the combined test+lint+assemblePreview run failed at `kspPreviewKotlin` after JVM Metaspace exhaustion (`-XX:MaxMetaspaceSize=384m`); `assemblePreview` alone in a fresh JVM succeeded.
- **APK:** `dist/Ember-1.1.0-alpha1-preview.apk` (`dev.toghrul.ember.next`, versionCode 7), `apksigner verify` OK, SHA-256 `ca023b72db5c9b4d8e268ec997e7fcce137108fca9859f97d81393cf5d6a1e0b`.
- **E2E (S3 tree, before the manual-log work-record fix):** Gradle 36 pass / 88 fail; Python 26 / 3. All F5 session tests pass. `PAIR-02`, `T1-F2-04`, `SCEN-05` fail on the §4 test defect.
- **Not verified:** no emulator or device run; new session screens have no dedicated UI test.

## 2026-11-29 (00:18–01:20 +04:00) — Takeover of AGY S4–S7 work and 1.1.0-rc1 (Claude Code)
- **Context:** AGY wrote S4–S7 code into the working tree between 00:01 and 00:14 while Claude Code was building B. AGY was then stopped by the user; Claude Code is the only writer since 00:18. The mixed beta1 APK was renamed `dist/DO-NOT-INSTALL-beta1-mixed-edits.apk`.
- **Review fixes:** test compile error in `UsageCorrelationTest`; CSV formula-injection guard in `DataLifecycleManager`; missing IQR / Spearman rho shown as `n/a` instead of `0.0` (`AskEmberEngine`, `AnalyticsScreen`). Added practice pool (lifetime recorded hours per task vs 10,000 h reference).
- **Tests:** `testDebugUnitTest` 225 tests, 0 failures. `lintDebug` 0 errors (Metaspace raised to 768m on the command line).
- **APK:** `dist/Ember-1.1.0-rc1-preview.apk` (`dev.toghrul.ember.next`, versionCode 9), SHA-256 `5994a2d47e38c89bba3388f3b4bbaad5d6eac7db0fac84c73098d36f1832998d`, `apksigner verify` OK.
- **E2E:** Gradle 41 pass / 83 fail; Python contracts 29/29. Most failures are reflection probes looking for method names or arities that differ from the implemented API (e.g. `computeAnalytics`, `exportFullArchive`); two real findings: `Start Focus` touch target 40 dp, light-theme luminance probe reads 0.0 under Robolectric.
- **Not verified:** no device or emulator run.

## 2026-11-29 (01:00–01:40 +04:00) — 1.1.0-rc2: Google Tasks sign-in (Claude Code)
- User created the Google Cloud Android OAuth client (package `dev.toghrul.ember.next`, debug SHA-1) and added a test user; approved downloading `play-services-auth`.
- Added `com.google.android.gms:play-services-auth:21.3.0` (resolved online once); Settings "Connect Google Tasks" uses `Identity.getAuthorizationClient().authorize()` with scope `tasks.readonly`; token passed to one sync call, never stored.
- Added `validateDueDate`, `validateAvailableMinutes`, `validateAvailableWindow` (`67507bb`).
- **Tests:** `testDebugUnitTest` 226, 0 failures. `lintDebug` 0 errors.
- **APK:** `dist/Ember-1.1.0-rc2-preview.apk`, versionCode 10, SHA-256 `5f20dafeb9272486e39ef9369578367b44a2f55a697f731492cc497e8df2177f`, `apksigner verify` OK.
- **Not verified:** live Google sign-in and sync (needs the phone); no device run.

## 2026-11-29 (13:56–18:50 +04:00) — 1.1.0-rc3 verification (Codex)
- **Branch:** Created `v1.1/rc3` from `v1.1/main` with the rc3 worktree changes intact; no push.
- **Targeted tests:** `testDebugUnitTest --tests '*GrowthFlowTest' --tests '*CalendarFlowTest' --tests '*UsageIndependenceTest' --tests '*UiRenderTest' --tests '*FocusIntegrationTest' --tests '*UsageSummaryTest'` — `BUILD SUCCESSFUL` in 5m09s.
- **Full unit suite:** `testDebugUnitTest` — XML reports contain **239 tests across 52 suites, 0 failures, 0 errors, 1 skipped**. `ScreenRenderTest` is opt-in and was skipped in this run.
- **Responsive screen renders:** `EMBER_SCREENS=1 testDebugUnitTest --tests '*ScreenRenderTest'` — `BUILD SUCCESSFUL` in 4m54s; 1 test, 0 failures/errors/skips; 26 PNGs in `app/build/screens/`. The Robolectric test sets Android animator duration scale to `0` to avoid draining the focus backdrop's infinite animation on the paused test looper.
- **Lint:** `lintDebug` — `BUILD SUCCESSFUL` in 5m43s; 0 errors, 24 warnings (dependency update suggestions, Compose modifier conventions, and KTX suggestions); report at `app/build/reports/lint-results-debug.html`.
- **Preview APK:** `assemblePreview` — `BUILD SUCCESSFUL` in 5m53s. `app/build/outputs/apk/preview/app-preview.apk` (`12,641,589` bytes), package `dev.toghrul.ember.next`, version `1.1.0-rc3`, label `Ember 1.1`; SHA-256 `0c866e47c83707bdecd1e96d20df2713c86f36c6e3074c98a9edfa7905b67b2a`.
- **Command settings:** Gradle 8.12.1, offline, no daemon, one worker, JVM cap `-Xmx640m -XX:MaxMetaspaceSize=768m`, protected by `.gradle/ember-build.lock`.
