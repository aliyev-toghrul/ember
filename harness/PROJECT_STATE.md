# Ember V1.1 Project State

> **Last Updated:** 2026-11-28 23:05 +04:00  
> **Execution Status:** ACTIVE — Claude Code owns execution; Gate A (S2) PASS; S3 done; preview `1.1.0-alpha1` built; next: MVP (Today/Week/Month view, light theme).  
> **Active Repository:** `/home/jowker/Projects/ember-v1.1` (branch `v1.1/main`)  
> **Canonical Baseline:** `/home/jowker/Projects/ember` @ `main` (`0a92fe9`, `v0.5.0`, `versionCode = 6`, Room `v5`)

---

## 1. Current Milestone & Sprint Status

| Milestone | Sprint | Status | Git Checkpoints on `v1.1/main` |
|---|---|---|---|
| **M1.A** | S0 — Historical Archaeology & Baseline Clone | **DONE (Gate PASS 5/5)** | `4376a09` |
| **M1.B** | S1 — Research Validation & Requirements Traceability | **DONE (Gate PASS 5/5)** | `30db084`, `f553d44`, `cd1c9c2` |
| **M1.C** | S2 — Architecture, Room v6 Schema & Migrations, Backup v5, Harness | **DONE (Gate PASS)** | `f906a7a`, `8cbc47b` (`challenger_1`, `reviewer_1`, `reviewer_2b` APPROVE; `challenger_2b` PASS; `auditor_3` paused in Phase 4b) |
| **E2E Track** | Parallel — Opaque-Box `e2e/` Suite (Tiers 1–4) | **RUN (57/152 before S3)** | Untracked sibling `e2e/` preserved (`43` fixtures, `152/152` invariants PASS) |
| **M2** | S3 — Flexible Session Engine & Hybrid Objective | **DONE (unit + lint; device unverified)** | — |
| **M3** | S4 — Task Management, Available Time & Google Tasks Sync | QUEUED | — |
| **M4** | S5 — Android Phone-Usage Integration & Correlation | QUEUED | — |
| **M5** | S6+S7 — 10-Dim Analytics, Recommender, Export & Deletion | QUEUED | — |
| **M6** | S8 — E2E Pass, Tier 5 Hardening & RC Verification | QUEUED | — |


## 2. Implemented S2 Artifacts
- **Schema & Persistence:** `EmberDatabase` `version = 6` (`20` entities, `app/schemas/dev.toghrul.ember.data.EmberDatabase/6.json`, `identityHash = 565f7f91962de5ce781491d8935c1987`), `MIGRATION_1_2`..`MIGRATION_5_6`, `EmberTypeConverters` (`'FLEXIBLE' -> TimingMode.COUNTDOWN`).
- **Backup Compatibility:** `Backup.kt` (`CURRENT_BACKUP_VERSION = 5`, full import `version in 1..5`, OAuth secret exclusion, `EmberStore.restore()` terminal/interrupted `activeDurationMs` derivation for `v1..v4`).
- **Sanitized `?immutable=1` Fixtures & Tests:** `app/src/test/resources/fixtures/{before_0_5_0_v4_sanitized.db, after_0_5_0_v5_sanitized.db, synthetic_core_backup_v4.json}`, `SanitizedFixtureMigrationTest.kt`, `BackupV5Test.kt`, plus expanded `MigrationTest.kt` and updated `UsageMigrationTest.kt`, `BackupTest.kt`, `GrowthBackupTest.kt`, `NextStepBackupTest.kt`.
- **Docs & Harness:** `docs/architecture/historical-archaeology.md` (line 46 fix: `4` commits), `docs/architecture/v1.1-architecture.md`, `docs/migration/migration-plan.md`, `AGENTS.md`, `CLAUDE.md`, `harness/*` (`6` files).

## 3. Verified Originals Preservation & External Blockers
- **Untouched Originals (`0a92fe9`):** `/home/jowker/Projects/ember` (`git status` clean) and `/home/jowker/Projects/ember-worktrees/*` unmodified.
  - `before-0.5.0/data/databases/ember.db` SHA-256: `bced615eedcd765516bc7a05ba796f9bda750fbfe0362a4de8f541c00b313bb3`
  - `after-0.5.0-first-launch/data/databases/ember.db` SHA-256: `eeb15390d90d6d923977eaebd3c31972c940845fdb09a12d9fdc745858444db8`
- **External Blockers:** `B1` (Google Tasks OAuth creds absent), `B2` (physical Android device absent), `B3` (human supervisor signature pending), `B4` (container `tmpfs` masking of `~/Downloads`, `~/Documents`). See `harness/KNOWN_ISSUES.md`.
- **Next Action:** Begin **M2 (Sprint S3)** — Flexible Session Engine (`TimingMode` runtime flows, `session_intervals` recording, 6-pillar `HybridGoalTag`, removing `DEFAULT_FOCUS_MINUTES = 50` & `1..180` runtime cap, multi-session task decoupling, Light+Dark `Theme.kt` + `tnum` + tick-ruler controls).
