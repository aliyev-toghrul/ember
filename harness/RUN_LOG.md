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
