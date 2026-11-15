# Ember major update coordination

## Current ownership — 2026-11-14 single-lead takeover

The current user request supersedes the older separate manager/builder ownership below. A single primary Codex owns architecture, implementation, integration and heavy local checks in `codex-phone-usage`. Old Ember_Builder remains stopped (last completed stop confirmed read-only); it must not be restarted. Short-lived read-only data inventory and Focus source review completed; neither edited files or ran heavy tools. The untracked `scripts/__pycache__/` and existing AVD/data remain preserved.

User approved proceeding with a dark blue/black fancy native design and delegated practical personal-version data policies. Scope includes original calendar/laptop/transfer work, not just S1; see the [current plan](../superpowers/plans/2026-11-14-personal-production.md) and [design](../superpowers/specs/2026-11-14-production-design.md). First native visual slice passed local focused/navigation tests, lint/debug assembly and signer comparison; native acceptance and full-version release remain pending. Main remains unchanged. Earlier assignments below are historical evidence, not a current instruction to wait for another manager or builder.

Current source now includes the Room5 durable archive/repository and separate bounded usage export; current checks and exact evidence are in [STATUS](../STATUS.md). The latest completed integration checkpoint is68 passing tests plus lint/debug APK; source hashes and remaining acceptance are linked from STATUS. Practical policies are settled in the current design:30 UTC days plus the current partial hour, stop retains, delete leaves off, no pre-enable/disabled backfill, separate export. No additional policy approval is pending.

The same primary continues background collection, calendar, real laptop capture/transfer and full native/signed update acceptance within the user's authorized goal. No main merge, schema5 install or new release has occurred. Native acceptance is deliberately batched after the integrated features; no old manager/builder assignment is a gate to continued work.

## Historical ownership and assignment records

The tables and reconciliation questions below predate the single-lead takeover. They preserve provenance; their approval/wait/ownership wording does not override the current request or plan.

| Current owner | Scope | Dependency | Status | Evidence | Next handoff |
| --- | --- | --- | --- | --- | --- |
| CODEX | S1 optional Today phone usage in `feature/phone-usage` | Accepted design5778174 and explicit Assignment2/November14 resume | Code verified; runtime acceptance pending |Full local134-test/lint/APK run passed before review;18 affected regressions and APK pass after3 reviewed fixes; Exact-code0899c08 CI43584561709 passed; guest boot/install/render and allowed-access state observed; user stopped emulator during the earlier pause; controlled refresh/revoke/core runtime acceptance pending | Complete S1 acceptance for Companion; no S2/merge |
| Companion | S1 read-only review; separate Focus accessibility code/doc in `agy-focus-visuals` | Current S1 source; completed AGY components | Review requested; Focus is a later integration slice | Separate Focus branch/evidence, no shared source ownership | Review S1, then assign next bounded slice |

**CODEX baseline:** main/origin/main `ac74a5f5d07efd3a217b11855d5fe0e77d298870`, clean at2026-11-09T06:01:11+04:00. New isolated branch `design/major-update-data`, worktree `/home/jowker/Projects/ember-worktrees/codex-data-design`; native creator lacks requested path/branch inputs, so explicit user placement was honored with `git worktree add ... -b design/major-update-data main`. No SDK/AVD/setup/build was run. Infrastructure is closed; its System UI cold-boot limitation remains in STATUS.

| Owner | Scope / owned output | Dependency | Status | Evidence | Next handoff |
| --- | --- | --- | --- | --- | --- |
| CODEX — Assignment1 | Data contracts, provisional slices; this board, [spec](../superpowers/specs/2026-11-09-major-update-data.md), [plan](../superpowers/plans/2026-11-09-major-update.md), music-only STATUS clarification | Current source/models/Room/backup/navigation/tests; current primary Android docs | Complete for review; independent read-only builder check findings reconciled and documentation audit passed; provisional, not implementation-approved | Source inventory/spec §1, primary Android links/installed API35 inspection §2, proposed contract §5; three review findings resolved below; no Android behavior tests executed | Companion reviews/reconciles and explicitly assigns next slice |
| AGY — parallel visual exploration | `docs/prototypes/major-update-2026-11-09/`; `docs/design/2026-11-09-ui-decisions.md`; proposed worktree `/home/jowker/Projects/ember-worktrees/agy-ui-exploration` | User's visual brief; can proceed independently using fixtures | User-assigned concurrently; outputs not inspected. Proposed directory was absent at CODEX's initial inspection; current runtime/completion unknown | User assignment, not a claim of checked prototype behavior | User relays AGY findings to Companion; CODEX does not wait or poll |
| Companion — reviewer/scope owner | Reconcile visual/data decisions; choose native implementation owner and slice | CODEX + AGY labeled deliverables | Review pending | Decision list below; plan is provisional | Accept/revise contracts, then assign S1 (or adjust order) |
| Future data builder — unassigned | S1 optional Today usage; S2 persistence/privacy; S3 best-effort background | Companion acceptance; S2 after S1, S3 after S2 | Proposed only | File map/interfaces/tests in plan | One reviewable commit/slice; share MainActivity/Settings sequentially |
| Future native UI builder — unassigned | S4 calendar/day details; S5 focus atmosphere/tactile controls | S4 needs S2 + route decision; S5 needs visual review and can be independent of usage | Proposed only | Spec §5 and plan S4/S5 | Coordinate shared Kotlin files through one integration owner; AGY prototype ownership is not Kotlin ownership |
| Later tracks — unassigned | Laptop collector/transfer, PostgreSQL learning, Play Store preparation; music deferred | Separate briefs/reviews | Deferred; no implementation authorization | Spec §7 states transfer boundary only | Companion assigns separately; no cloud prerequisite for Android slice |

## Historical reconciliation questions — superseded by current design

- Usage means **observed foreground/resumed time**, with per-device union and explicit unknown/partial/stale state. AGY must not make app-duration sum, attention, productive minutes, or a phone+laptop total the same number.
- Today must distinguish loading, observed-empty, ready estimate, partial, unavailable and error while keeping habits independent. Cached refresh isn't a blank full-screen spinner. Confirm compact coverage/last-read affordance and first3 app rows.
- Calendar entry/date navigation are unresolved. Existing completion dates are pinned; session/work/Recall instants project in the view zone. Historical session active time cannot be reconstructed across pauses/midnight; no invented exact focus timeline.
- Confirm30-day usage retention, separate usage export, no pre-enable backfill, and delete/re-enable read-floor semantics. These are CODEX recommendations, not recorded user approvals.
- Confirm FOLLOW_DEVICE/DAY/NIGHT default and haptic preference; focus transitions keep existing timer/generation/unsaved-note semantics. External music remains manually controlled.

## Assignment1 evidence and timing

Start:2026-11-09T06:01:11+04:00 (02:01:11Z). Deliverables finalized before commit:2026-11-09T06:23:48+04:00. Read-only builder check returned three material gaps: knownness synchronization, uncertainty overlapping valid evidence, and an ineffective restore barrier; all were revised in spec §4–6 and plan S1/S2. Self-review also separated consent epochs from commit generations, made the core wrapper generic/cache-safe, and assigned a typed core read-error channel. No second independent review is claimed. Exact four-file scope, music-only STATUS diff, preserved cold-boot wording, relative links, code fences and spec/plan contract checks passed; no build/emulator/API behavior verification was run. Blocking wait: none known; no wait on AGY. Reviewer/revision elapsed time is reported as elapsed review work, not measured model-compute time or a speedup claim.

Allowed change set is exactly these four paths: this board; `docs/superpowers/specs/2026-11-09-major-update-data.md`; `docs/superpowers/plans/2026-11-09-major-update.md`; scoped music wording in `docs/STATUS.md`. Application/Gradle/manifest/schema, AGY paths and main are not modified by this branch. Plan/spec are proposed; API/source facts and unrun verification are labeled separately. Commit identity is supplied with the CODEX handoff rather than a self-referential hash inside its own content.

Revision work was timed from 2026-11-09T02:18:03.536715+00:00 through 2026-11-09T02:23:00.637037+00:00 (297s). The earlier reviewer turnaround was not separately timed; no quantitative parallel speedup or human blocking delay is claimed.
