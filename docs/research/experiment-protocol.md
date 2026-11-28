# Ember V1.1 N-of-1 Observational Experiment Protocol

> **Status:** Sprint S1 (Milestone M1.B) study protocol — awaiting human academic supervisor review (`supervisor-approval.md`)  
> **Design:** Single-case ($N = 1$) intensive longitudinal **observational** study (non-interventional, non-randomized) adapted from **SCRIBE 2016** (Tate et al., 2016; 26 items across 6 domains) and **CENT 2015** (Vohra et al., 2015; Shamseer et al., 2015).  
> **Primary Window:** **30 consecutive calendar days**, extendable in **14-day increments** up to a pre-registered cap of **72 days**.

---

## 1. Study Objectives & Non-Interventional Scope

This protocol evaluates the ecological validity, measurement completeness, planning calibration, attention fragmentation, and energy-timing patterns of a single adult user (`N = 1`) operating Ember V1.1 during normal daily work and study (`RQ1`–`RQ5` in [`research-questions.md`](./research-questions.md)).

- **No Experimental Randomization or Blinding:** Because this is a personal observational self-tracking study, sessions are not randomized across treatment arms, and no causal treatment effect is claimed.
- **Lapse-Tolerant Lived Informatics (Epstein et al., 2015; Zijlstra & Sonnentag, 2006):** Rest days and illness days are explicitly marked in `daily_checkins` (`REST_DAY` / `ILLNESS_DAY`) so recovery periods are separated from unlogged MNAR gaps and never treated as zero work.
- **Historical `v4`/`v5` Session Exclusion:** Pre-V1.1 migrated sessions (the 4 existing user rows in `before-0.5.0` / `after-0.5.0-first-launch` documented in [`historical-archaeology.md`](../architecture/historical-archaeology.md)) retain `activeDurationMs` backfilled strictly from `durationMs - remainingMs` (never `endedAtMs - startedAtMs`), carry `NULL` for `breakDurationMs`, `interruptionCount`, `expectedDurationMs`, ratings, `outcome`, and `hybridGoalTag`, and are **excluded from V1.1 study covariate denominators** so pre-study legacy rows do not distort Days 1–30 metrics.

---

## 2. Observation Timeline, Reactivity Window & Extension Rules

### 2.1 Timeline Structure
| Phase / Checkpoint | Calendar Span | Purpose & Protocol Rule |
|---|---|---|
| **Baseline / Run-In Reactivity Window** | **Days 1–5** | Part of the 30-day capture, pre-registered for sensitivity comparison (**Days 1–5 vs. Days 6–30**) to inspect early self-monitoring / Research Participation Effects (McCambridge et al., 2014). |
| **Primary Observational Window** | **Days 1–30** | Core 30-day N-of-1 longitudinal period matching `UsageStore`'s 30-day rolling retention (`UsageStore.kt:48, 289`). *(Architectural guard: S5/S6 must persist materialized per-session `PhoneExposureResult` and daily `UsageDayData` snapshots — or guard `UsageStore.prune()` while an active `experiment_config` extension $> 30$ days is running — so extended Days 31–72 evaluations never lose Days 1–42 telemetry.)* |
| **Extension Increment 1** | **Days 31–44 (+14d)** | Triggered automatically at Day 30 review only if **any** adequacy criterion (§3) is unmet and futility/burden stop criteria (§4) are not met. |
| **Extension Increment 2** | **Days 45–58 (+14d)** | Second 14-day extension if adequacy remains unmet at Day 44. |
| **Extension Increment 3 (Max Cap)** | **Days 59–72 (+14d)** | Final pre-registered extension increment; **protocol hard-caps at Day 72** to prevent indefinite observation drift. |

### 2.2 Daily Operational Capture Routine (Zero-Friction EMA)
1. **Manual Available Time (Optional Daily/Window Entry):** Record expected daily or window focus capacity in `available_time_entries` (`availableMinutes > 0`). If omitted, remains `NULL`.
2. **Pre-Session Check-in (Optional Skip Allowed):** Select task (local or cached Google Tasks read-only item), optional `expectedDurationMs`, optional `startingEnergy` (`1..5`, or *"Not recorded / Skip"* = `NULL`), optional `hybridGoalTag`, and `timingMode` (`COUNTDOWN`, `OPEN_STOPWATCH`, or `MANUAL_LOG`).
3. **During-Session Tracking:** Record active work and explicit `BREAK` / `INTERRUPTION` segments (`session_intervals`). Finishing a session never automatically marks the parent task completed.
4. **Post-Session Check-in (Optional Skip Allowed):** Record `outcome` (5 levels), optional `focusRating` (`1..5`), `difficultyRating` (`1..5`), and `endingEnergy` (`1..5`). Skipped items remain `NULL`.
5. **End-of-Day / Rest Marking:** Record `REST_DAY` or `ILLNESS_DAY` in `daily_checkins` on planned days off.
6. **Passive Android Usage Ingestion (When Physical Device Active):** `UsageWork` (`UsageBackground.kt:53`, 15-min `PeriodicWorkRequest`) plus Today-resume syncs `UsageEvents` within the `48`-hour `UsageCollector` lookback (`UsageCollector.kt:43`) into `UsageStore` (`30`-day rolling retention) before Android's ~7–14 day OS `queryEvents` pruning window expires.

---

## 3. Quantitative Adequacy Thresholds (Day 30 / +14-Day Gate)

At Day 30 (and at Day 44 / Day 58 if extended), Ember's S6 experiment tracker evaluates four pre-registered quantitative adequacy criteria:

| # | Criterion | Required Threshold | Calculation & Denominator Rule | Methodological Justification |
|---|---|---|---|---|
| **A1** | **Active Observation Days** | **$\ge 24 / 30$ active days** ($\ge 80\%$ adjusted compliance, with **floor $\ge 20$ eligible & $\ge 20$ active days**) | Define `eligible_days = Window_days - Marked_REST_or_ILLNESS_days_without_sessions` (any day with $\ge 1$ valid V1.1 session counts as an active eligible day so $0 \le \text{active\_days} \le \text{eligible\_days}$). If `eligible_days == 0`, return `completenessRate = null` (never `0/0`, A1 not met). **Pass iff ALL hold:** `eligible_days >= 20`, `active_days >= 20`, AND `active_days / eligible_days >= 0.80` (prevents `29 rest + 1 active` or `22 rest + 8 active` from passing a 30-day window). | Aligns with Stone & Shiffman's ~80% EMA benchmark and Wen et al. (2017)'s 78.3% compliance figure *(pediatric/adolescent meta-analysis caveat noted)* while enforcing minimum longitudinal volume. |
| **A2** | **Complete Core-Covariate Sessions** | **$\ge 45$ complete sessions** | Closed V1.1 sessions (`status IN {FINISHED, CANCELLED, INTERRUPTED}` across `timingMode IN {COUNTDOWN, OPEN_STOPWATCH, MANUAL_LOG}`, where `MANUAL_LOG` has `status = FINISHED` and `activeSlot = NULL`; excluding `v4`/`v5` migrated rows) with non-null `activeDurationMs`, `focusRating`, `difficultyRating`, and `startingEnergy`. | Ensures sufficient observations for AR(1) diagnostics and subgroup strata ($n \ge 5$ per WWC, Kratochwill et al., 2013) across energy/time-of-day splits. |
| **A3** | **Paired Planning-Calibration Sessions** | **$\ge 30$ planned-vs-actual pairs** | Closed V1.1 sessions with non-null `expectedDurationMs` and non-null `activeDurationMs`. | Stabilizes signed error ($E$) and ratio ($R$) median/IQR and block-bootstrap interval widths for `RQ1`. |
| **A4** | **Android Telemetry Coverage** | **$\ge 21$ synced telemetry days** *(or documented device-blocker mode)* | Calendar days within the active window having `UsageDayData != null` (`READY` or bounded `PARTIAL`, `coverageStatus != UNAVAILABLE_*`) overlapping recorded sessions; if running offline-fixture verification only without a physical Android device (Blocker B2), record `HARDWARE_BLOCKED` explicitly. *(Materialized per-session `PhoneExposureResult` / daily snapshots must be persisted before `UsageStore.prune()`'s 30-day cutoff so extensions to Days 44–72 retain Days 1–42 exposure.)* | Ensures $\ge 70\%$ day coverage within `UsageStore`'s 30-day window while mitigating ~7–14 day OS `queryEvents` expiry and locked-device `null` gaps. |

**Decision Rule at Checkpoint (`Day 30`, `Day 44`, `Day 58`):**
- **Evaluate Futility / Unreachability Stop Rules (§4) First:** If any stop rule triggers (including Cumulative A1 Unreachability by Day 72), close immediately and analyze accumulated data transparently with exact `n`, `nMissing`, and stop reason.
- **All A1–A4 Met** (with A4 either $\ge 21$ days or documented `HARDWARE_BLOCKED`): Close primary capture window and execute [`statistical-analysis-plan.md`](./statistical-analysis-plan.md).
- **Any Criterion Unmet & Futility Criteria Not Triggered:** Extend by **+14 days** (up to max Day 72) and log the exact extension reason in `experiment_config`.

---

## 4. Formal Futility & EMA-Burden Stop Criteria

Observation MUST terminate early (or close without further extension) if any of the following pre-registered stop rules trigger:

1. **Max Pre-Registered Duration Cap:** Day **72** is reached (`30 + 3 × 14` days). Analyze accumulated data transparently with exact `n` and `nMissing` caveats rather than extending indefinitely.
2. **Severe Compliance Collapse (Rolling 14-Day Futility Stop):** Evaluated **only starting on `Day >= 14`** over the trailing window `[Day - 13, Day]`. Let `eligible_days_14d = 14 - Marked_REST_or_ILLNESS_days_without_sessions_14d`. If `eligible_days_14d < 7` (e.g., `14 rest` or `13 rest + 1 unlogged`), suppress this stop check as `"insufficient_eligible_days"` (never dividing by `0` or collapsing from a single missed day). When `eligible_days_14d >= 7`, trigger early stop if `active_days_14d / eligible_days_14d < 0.50`, indicating the current logging protocol is unsustainable in daily life (Epstein et al., 2015).
3. **Cumulative A1 Unreachability Stop (`Day 30`, `Day 44`, `Day 58` Checkpoints):** At checkpoint $T \in \{30, 44, 58\}$, compute the maximum achievable cumulative `A1` and active days by Day 72 assuming 100% active compliance and zero additional rest days across the remaining $72 - T$ days:
   $$\text{max\_achievable\_active}(T) = \text{active\_days}(T) + (72 - T), \qquad \text{max\_achievable\_A1}(T) = \frac{\text{active\_days}(T) + (72 - T)}{\text{eligible\_days}(T) + (72 - T)}$$
   If $\text{max\_achievable\_A1}(T) < 0.80$ **or** $\text{max\_achievable\_active}(T) < 20$ (for example, `15/30` active at Day 30 yields `57/72 = 0.7917 < 0.80`), trigger **Futility Stop (`"futility_a1_unreachable"`)** immediately at checkpoint $T$ instead of running mathematically unreachable extensions through Day 72.
4. **Participant-Reported EMA Burden / Fatigue:** The participant chooses to halt at any checkpoint because pre/post-session check-ins create measurable distraction or extraneous cognitive load (Sweller et al., 2011; Shiffman et al., 2008).
5. **Protocol Integrity Disruption:** An unrecoverable data loss or major schema/collector disruption invalidates the observation window; document the exact breakpoint date per CENT/SCRIBE rather than stitching incompatible eras silently.

---

## 5. SCRIBE 2016 (26-Item) & CENT 2015 Adaptation Mapping

Because Ember V1.1 is an **observational** single-case protocol rather than an interventional ABAB or randomized crossover N-of-1 trial, SCRIBE items concerning randomization/blinding/intervention fidelity are explicitly marked *"N/A — observational single-case adaptation"* rather than omitted silently:

| SCRIBE 2016 Domain (Items) | Ember V1.1 Protocol Coverage |
|---|---|
| **Title & Abstract (1–2)** | Identifies N=1 observational longitudinal design, variables, and primary/extension duration (`30 + 14d`). |
| **Introduction (3–4)** | Grounded in [`research-foundations.md`](./research-foundations.md) and idiographic `RQ1`–`RQ5` in [`research-questions.md`](./research-questions.md). |
| **Method — Ethics, Setting, Participant (5–8)** | Covered in [`privacy-and-limitations.md`](./privacy-and-limitations.md) & [`supervisor-approval.md`](./supervisor-approval.md); $N = 1$ adult software engineer/learner on local Android device. |
| **Method — Design, Measures, Blinding, Procedural Fidelity (9–16)** | Single observational phase (with pre-registered Days 1–5 reactivity sensitivity split); exact Room `v6` operational definitions; blinding/randomization marked N/A (observational); Android `UsageWork` 15-min & `48h` lookback fidelity rules. |
| **Method — Analyses (17–18)** | Pre-specified in [`statistical-analysis-plan.md`](./statistical-analysis-plan.md) (descriptive-first, tie-aware Kendall's $\tau_b$, AR(1) Durbin-Watson/lag-1 ACF + block bootstrap, `n < 5` suppression, zero-imputation ban). |
| **Results & Discussion (19–24)** | Enforced in S6 `AnalyticsScreen` / study report: sequence/completeness reporting, raw `n` & `nMissing`, Days 1–5 sensitivity check, non-ergodic/non-causal limitations. |
| **Other — Registration & Funding/COI (25–26)** | Git-versioned pre-study specification in `ember-v1.1` before data collection; zero commercial sponsor or external funding. |
