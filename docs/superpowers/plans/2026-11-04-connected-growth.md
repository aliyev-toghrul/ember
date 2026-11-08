# Connected Growth Implementation Plan

**Goal:** Deliver a native Today → focus → saved work → Progress/Recall → resume flow, including unfinished work.
**Architecture:** Keep the existing session engine and task-scoped Next step. Add Room records for optional outcomes/milestones, session work context, Recall prompts and attempts, using EmberStore's existing mutex/transaction. Notebook text remains owned by sessions; evidence can reference a same-task session without copying its text.
**Tech stack:** Existing Kotlin, Compose, Room and serialization; no added runtime dependencies.
**Spec:** 2026-10-28-growth-design.md, refined by the user's explicit 2026-11-04 scope.

## Scope and rulings

The Nov 4 request authorizes implementation of the existing connected design. No new discovery or approval gate is needed. Implement inline, then obtain a fresh code review. Repository is non-Git; preserve a source archive instead of initializing Git/worktrees.

- Native Today/Progress/Recall roots; existing task details, Notebook, settings, leaderboard and check-in remain accessible.
- Roadmaps are optional flat outcomes/milestones with explicit selection and completion. No calendar deadlines, imported/demo progress, automatic mastery or agent integration.
- Before focus: show task Next step and optional milestone finish condition. Optional session-specific first step/expected result can be entered without changing the task's Next step.
- Work capture: existing session title/note, optional blocker, independent contribution, assistance label, artifact HTTP(S) URL, same-task existing Notebook source, and task Next step. Save atomically. Stopping early preserves elapsed work and opens capture without awarding completion.
- Assistance defaults to Not recorded; Independent, Hints/explanation, Review, Assisted implementation are descriptive, not grades.
- Recall: manual question/reference, source session, typed or mental attempt before reveal, explicit self-assessment and manual next date; retain immutable attempt snapshots.
- Additive Room3→4; backup4 accepts1–4; validate all collections/references before replacement. Keep interruption/reminder normalization and 8MB limit.
- Preserve historical schemas/APKs. Candidate release0.4.0/code5 only after connected flow works.

## Review focus

Stale drafts/imported same IDs; duplicate save; cross-task source ownership; active timer conflicts; archived owners; screen restoration and small/large-font scrolling. No operation silently grants task or milestone credit.

## Tasks

- [x] Persistence: add GrowthModels.kt, GrowthValidation.kt, GrowthStore.kt and RecallStore.kt; extend Database.kt/Backup.kt/EmberStore.kt. Tests: complete flow, early stop, atomic next step, owner validation, stale/duplicate saves, backup envelope and migration1/2/3→4, file-backed reopen.
- [x] State and native UI: extend EmberViewModel; TodayScreen, ProgressScreen, WorkScreen and RecallScreen; connect MainActivity/FocusScreen. Use explicit callbacks and durable route IDs. No real-user sample data.
- [x] Interaction proof: extend native semantics scenarios for Today→real start→early stop→capture→milestone→Recall→resume, ordinary task and no-credit assertions; native screenshots at phone/landscape/large font. Existing regression suite remains.
- [x] Independent review and fix material findings. Run testDebugUnitTest, lintDebug, assembleDebug separately with --offline --no-daemon --max-workers=1. Verify signature against0.3.0, zip alignment/version/permissions. Record untested physical-device cases and deliver APK with verification-v04.md.

## Evidence ledger

- Baseline source archive: .tooling/growth-2026-11-04/source-before.tar.gz. Source confirms version0.3/code4, schema3 and no native growth implementation.

Final: native flow,102-test suite, lint and build passed; same-signer0.4.0 APK delivered. See verification-v04.md for exact evidence and physical/responsive limits.
