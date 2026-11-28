# Ember V1.1 — Resume Checkpoint

> **STATUS (2026-11-29 01:30 +04:00):** ACTIVE under Claude Code; it is the only writer (AGY stopped). Do not run two agents on this tree.
> **Done:** S0–S3, S4–S7 drafts reviewed → **1.1.0-rc1** (`b814385`), APK `dist/Ember-1.1.0-rc1-preview.apk`. Evidence in `RUN_LOG.md`.
> **Next:**
> 1. Reading tracker (long-term goal, target date, daily page) — waiting for user choice: main DB v7 (needs e2e harness update) or separate DB.
> 2. Google Tasks live sign-in — waiting for user's Cloud setup ("done") and approval to download `play-services-auth`. Steps: `docs/integration/google-tasks.md`.
> 3. E2E: most remaining failures are probe name/arity mismatches against the implemented API; 3 assertions wait on the FLEXIBLE→COUNTDOWN decision (`KNOWN_ISSUES.md` §4).
> 4. Device smoke test of rc1 by the user.

---

## Historical pause record (superseded)


> **STATUS:** `PAUSED BY USER (2026-11-28 20:14 +04:00 / 16:14Z)` — Weekly Quota Preservation.  
> **DO NOT RESUME WITHOUT EXPLICIT USER AUTHORIZATION.**  
> **Preservation Policy:** Nothing was deleted, reverted, or discarded. `HEAD` remains intact at `8cbc47b` on `v1.1/main`, untracked sibling `e2e/` is preserved, and all original repos/DBs remain unmodified.

---

## 1. Repository, Branch & Integrity Anchor

- **Isolated Teamwork Workspace:** `/home/jowker/Projects/ember-v1.1`
- **Branch & `HEAD`:** `v1.1/main` @ `8cbc47b` (`docs(s2): add V1.1 architecture, migration plan, and engineering harness`, following `f906a7a`, `cd1c9c2`, `f553d44`, `30db084`, `4376a09`, `0a92fe9`)
- **Uncommitted Working Tree Items (Intentional — Preserve):**
  - `e2e/` (untracked sibling E2E Testing Track directory: `43` deterministic offline fixtures, `e2e/run_e2e.sh`, `e2e/harness/*`, `152` authored tests across Tiers 1–4; `verify_contracts.py` PASS `152/152`)
  - Pause/checkpoint edits in `harness/{RESUME_CHECKPOINT.md,PROJECT_STATE.md,SPRINT_PLAN.md,RUN_LOG.md}` (kept uncommitted to avoid altering `8cbc47b` before final M1.C Auditor sign-off)
- **Canonical Baseline (Untouched):** `/home/jowker/Projects/ember` @ `main` (`0a92fe9`, `v0.5.0`, `versionCode = 6`, Room `v5`, `git status` clean)
- **Untouched Worktrees & Personal Production DBs:** `/home/jowker/Projects/ember-worktrees/*` untouched:
  - `before-0.5.0/data/databases/ember.db` SHA-256: `bced615eedcd765516bc7a05ba796f9bda750fbfe0362a4de8f541c00b313bb3`
  - `after-0.5.0-first-launch/data/databases/ember.db` SHA-256: `eeb15390d90d6d923977eaebd3c31972c940845fdb09a12d9fdc745858444db8`

---

## 2. Exact Sprint, Milestone & Verification Status at Pause

| Milestone | Sprint(s) | Status at Pause | Commits / Evidence |
|---|---|---|---|
| **M1.A** | **S0** — Historical Archaeology & Isolated Clone | **DONE (Gate PASS 5/5)** | `4376a09` · `181/181` Gradle tests, `0` lint, `14/14` Python tests, reproducible `app-debug.apk`, `docs/architecture/historical-archaeology.md`, `docs/UI_DESIGN_REFERENCES.md` |
| **M1.B** | **S1** — Research Validation & Requirements | **DONE (Gate PASS 5/5)** | `30db084`, `f553d44`, `cd1c9c2` · all 6 `docs/research/*` files + `docs/specs/v1.1-requirements.md` |
| **M1.C** | **S2** — Room `v6`, Backup `v5`, Architecture & Harness | **COMMITTED; Gate 4/5 Verified, 1/5 Interrupted** | `f906a7a`, `8cbc47b` · `challenger_1` (**APPROVE**), `reviewer_1` (**APPROVE** — `193/193` Gradle + `0` lint + `assembleDebug` + `14/14` Python), `reviewer_2b` (**APPROVE** — `40/40` targeted Gradle + `14/14` Python), `challenger_2b` (**PASS** w/ 2 low-sev observations — `31/31` Backup tests, zero PII leaks, `14/14` Python, `handoff.md` saved at `20:15 +04:00`); `auditor_3` stopped in Phase 4b (`task-42` target-scoped Gradle) after completing Phases 1–4a (`24/24` originals SHA-256 match, `14/14` Python OK) |
| **E2E Track** | Parallel — Opaque-Box `e2e/` Suite (Tiers 1–4) | **AUTHORED & PAUSED BEFORE GRADLE** | `43` offline fixtures + `152` tests (`65` T1 + `65` T2 + `15` T3 + `7` T4), `verify_contracts.py` **PASS `152/152`**; holding `e2e/run_e2e.sh --tier all` + 5-agent verification wave for M1 close |
| **M2** | **S3** — Flexible Session Engine & Hybrid Objective | **QUEUED (Not Started)** | Depends on M1 gate PASS |
| **M3** | **S4** — Task Management, Available Time & Google Tasks | **QUEUED (Not Started)** | Depends on M2 |
| **M4** | **S5** — Android Phone-Usage Integration & Correlation | **QUEUED (Not Started)** | Depends on M2 |
| **M5** | **S6+S7** — Analytics Engine & Personalized Planner | **QUEUED (Not Started)** | Depends on M3, M4 |
| **M6** | **S8** — E2E Pass, Tier 5 Hardening & RC Verification | **QUEUED (Not Started)** | Depends on M5, E2E Track |

---

## 3. Stopped / Paused Agent Registry & Outstanding Assignments

Verified at `2026-11-28 20:16 +04:00`: **0 active subagents**, **0 background/cron tasks**, **0 running Gradle/Kotlinc/Ember processes**.

| Agent Name | Role / Level | Conversation ID | Pre-Pause Timers Stopped | State at Pause & Outstanding Assignment |
|---|---|---|---|---|
| `teamwork` (Sentinel) | Top-level Sentinel | `86b3c149-ebbd-450c-86ea-763c6c2157de` | `task-37` (`*/8`), `task-38` (`*/10`) | Terminated on pause; resume requires fresh Teamwork orchestrator/team launch from this checkpoint |
| `teamwork_orchestrator_r1` | Project Orchestrator | `b547607e-ada6-4171-adc8-2840fbfaa660` | `task-63`, `task-550` | Spawn `5/16`; awaiting `sub_orch_m1` (`M1.C`) & `sub_orch_e2e` before launching `M2`–`M6` |
| `sub_orch_m1` | Milestone M1 Sub-Orchestrator | `94b9f93e-2fb2-46e5-847f-e767c262943a` | `task-22`, `task-493` | Spawn `3/16`; `M1.A` & `M1.B` PASS; awaiting `sub_orch_m1c` completion to close M1 |
| `sub_orch_m1c` | Sprint S2 (`M1.C`) Sub-Orchestrator | `757e5559-bfa3-4867-908a-a195a91bd430` | `task-20`, `task-218` | Spawn `12/16`; `4/5` verifiers complete; outstanding: finalize `GATE_STATUS.md` after fresh M1.C Forensic Auditor completes Phase 4b & writes handoff |
| `sub_orch_e2e` | E2E Track Sub-Orchestrator | `c0aef98e-8d7d-4d20-8db8-9aff7e510867` | None (already stopped) | Spawn `8/16`; `0` pending workers; awaiting M1 finish to run `e2e/run_e2e.sh --tier all` + 5-agent verification wave + publish `TEST_READY.md` |
| `teamwork_challenger_m1c_r1_1` | S2 Empirical Challenger 1 | `9c70296f-1924-49be-8da0-2829ac4ae5da` | — | **Completed (`APPROVE`)** — `handoff.md` saved |
| `teamwork_reviewer_m1c_r1_1` | S2 Primary Reviewer 1 | `ec64fff2-94bd-4915-b4d8-b03b24f98471` | — | **Completed (`APPROVE`)** — `handoff.md` saved |
| `teamwork_reviewer_m1c_r1_2b` | S2 Secondary Reviewer 2 | `8997905d-4604-4de3-a5a3-0e0de4158c50` | — | **Completed (`APPROVE`)** — `handoff.md` saved |
| `teamwork_challenger_m1c_r1_2b` | S2 Empirical Challenger 2 | `c3f42e09-75c4-4f7e-9d42-c00a627e1889` | — | **Completed (`PASS`, 2 low-sev observations)** — `handoff.md` written `20:15 +04:00` just prior to pause |
| `teamwork_auditor_m1c_r1_3` | S2 Forensic Auditor (attempt 3) | `fb41d918-9b81-4df0-979c-4d4506769a3d` | — | **Interrupted in Phase 4b** — Phases 1–4a done (`24/24` originals SHA-256, `14/14` Python OK); fresh Forensic Auditor must finish target-scoped Gradle migration/backup check + write `handoff.md` |

*(Historical completed/superseded S0–S2 agent records remain preserved in `/home/jowker/.gemini/antigravity-cli/scratch/teamwork/86b3c149-ebbd-450c-86ea-763c6c2157de/.agents/teamwork/`.)*

---

## 4. Key State, Spec & Teamwork Artifact Paths

- **Teamwork Run State Root:** `/home/jowker/.gemini/antigravity-cli/scratch/teamwork/86b3c149-ebbd-450c-86ea-763c6c2157de/.agents/teamwork/`
  - `ORIGINAL_REQUEST.md` — verbatim approved user prompt + supplemental UI design references
  - `PROJECT.md` — global architecture, `F1`–`F13` inventory, `M1`–`M6` + E2E contracts
  - `TEST_INFRA.md` — E2E Tier 1–4 test plan (`TEST_READY.md` not yet published)
  - `teamwork_orchestrator_r1/progress.md` — updated orchestrator pause pointer
  - `sub_orch_m1c/GATE_STATUS.md` + `teamwork_challenger_m1c_r1_2b/handoff.md`
- **Repository Docs & Harness (`/home/jowker/Projects/ember-v1.1/`):**
  - `AGENTS.md`, `CLAUDE.md`, `harness/{PROJECT_STATE,SPRINT_PLAN,DECISIONS,KNOWN_ISSUES,RUN_LOG,ACCEPTANCE_CRITERIA,RESUME_CHECKPOINT}.md`
  - `docs/architecture/{historical-archaeology,v1.1-architecture}.md`, `docs/migration/migration-plan.md`
  - `docs/research/{research-foundations,research-questions,experiment-protocol,statistical-analysis-plan,privacy-and-limitations,supervisor-approval}.md`
  - `docs/specs/v1.1-requirements.md`, `docs/UI_DESIGN_REFERENCES.md` (mirror at `/home/jowker/Documents/ember_v1_1_ui_design_references.md`)
- **Known External Blockers (`harness/KNOWN_ISSUES.md`):** `B1` Google Tasks OAuth credentials absent, `B2` physical Android device absent, `B3` academic supervisor signature pending, `B4` sandbox `tmpfs` masking of `~/Documents` & `~/Downloads`.

---

## 5. Exact Resume Procedure (Run Only After Explicit User Authorization)

1. **Sanity Check Before Spawning:** Verify `/home/jowker/Projects/ember-v1.1` (`v1.1/main` @ `8cbc47b`, untracked `e2e/` + `harness/*`), confirm originals SHA-256s unchanged, and ensure `GRADLE_USER_HOME` points to writable `/dev/sda3` storage (never `/tmp`, due to 3.9G tmpfs). Always pass `--offline --no-daemon --max-workers=1`.
2. **Close Sprint S2 (`M1.C`) & Milestone `M1`:**
   - Review the 4 saved S2 verifier handoffs (`challenger_1`, `reviewer_1`, `reviewer_2b`, `challenger_2b`'s 2 low-sev observations in `teamwork_challenger_m1c_r1_2b/handoff.md`).
   - Run a fresh Forensic Auditor against `f906a7a` & `8cbc47b` to finish Phase 4b (`SanitizedFixtureMigrationTest`, `BackupV5Test`, `MigrationTest`) and emit `CLEAN`.
   - Record `M1.C` & `M1` Gate **PASS** in `harness/PROJECT_STATE.md` / `SPRINT_PLAN.md` / `RUN_LOG.md` (and commit pause/gate docs cleanly without touching `e2e/`).
3. **Execute E2E Track Stage 3+ & Milestone `M2`–`M6` (Serialize Gradle):**
   - Run `e2e/run_e2e.sh --tier all` + 5-agent verification wave -> publish `TEST_READY.md` (respecting cross-track Gradle lock `.gradle/ember-build.lock`).
   - Execute **M2 (S3: Flexible Session Engine + UI Design System)** -> **M3 (S4: Tasks + Google Tasks Sync)** -> **M4 (S5: Android Usage Correlation)** -> **M5 (S6+S7: Analytics + Recommender + Export/Deletion)** -> **M6 (S8: E2E Tiers 1–4 + Tier 5 Adversarial Hardening + Reproducible RC Build & Verification)**.
