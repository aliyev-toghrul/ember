# Ember V1.1 — Release Scope

First goal: a stable, installable, offline-first APK. Requirement IDs refer to
[`specs/v1.1-requirements.md`](specs/v1.1-requirements.md). Sprint numbering follows
[`../harness/SPRINT_PLAN.md`](../harness/SPRINT_PLAN.md) (planner and export/deletion are S7).

## MVP (first installable release)

| Capability | Req / AC | Existing baseline | Work left |
|---|---|---|---|
| Local tasks, categories, completions, streaks | R4, AC-3 | Working | Regression only |
| Flexible sessions: countdown, stopwatch, manual log; pause/resume; intervals; no 180-min cap | R4, AC-4 | 1–180 min countdown | S3 |
| Optional self-reports (difficulty, focus, energy, outcome, goal tag), `NULL` when skipped | R4, AC-4 | Schema only | S3 |
| Today view, session history, calendar, day detail | AC-3 | Working | Show new session modes |
| Descriptive history: counts and recorded active time for today / week / month, with `n` | R7 (subset of AC-8) | Progress screen | Slice of S6 |
| Backup export / restore v5 (imports v1–v5), no secrets | AC-2 | Done in S2 | Regression only |
| Room v4/v5 → v6 migration | AC-2 | Done in S2 | Regression only |
| Side-by-side installable APK and install notes | AC-13 | Debug APK | Release step |

## MVP-plus (add only if it does not delay the APK)

| Capability | Notes |
|---|---|
| Ask Ember: local, deterministic Q&A over sessions, tasks, history | No network, no model; explicit intent list; needs S3 queries first |
| Task priority and due date, manual available time (AC-5, local part) | S4 local slice |
| Light theme parity and the new visual system | Applied to new and touched screens first |

## Optional integrations (gated, must degrade cleanly)

| Capability | Gate |
|---|---|
| Google Tasks read-only sync (AC-5) | Blocker B1: OAuth credentials absent |
| Session phone-usage exposure (AC-6) | Usage Access permission; device check is Blocker B2 |

## Later release

| Capability | Req / AC | Why later |
|---|---|---|
| Full 10-dimension analytics, bootstrap intervals, adequacy tracker | AC-8 | Needs recorded V1.1 data to be meaningful |
| 6-signal task recommender / planner | AC-9 | Needs history; `n < 2` fallback until then |
| Full JSON/CSV archive and atomic delete-all | AC-7 | Core backup covers MVP portability; delete via Android app-data clear until S7 |
| Tier 5 adversarial hardening | AC-12 | After features exist |

## Human-gated

Supervisor signature (Blocker B3, AC-10). Does not block the app build.
