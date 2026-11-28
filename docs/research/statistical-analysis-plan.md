# Ember V1.1 Statistical Analysis Plan (SAP)

> **Status:** Sprint S1 (Milestone M1.B) pre-specified analysis plan  
> **Governs:** S6 `AnalyticsEngine` (`domain/AnalyticsEngine.kt`), `AnalyticsScreen`, and post-window N-of-1 study evaluation.  
> **Contract Alignment:** Implements `PROJECT.md § Interface Contracts #5` (`DescriptiveSummary`) and R2/R7 analytical guardrails.

---

## 1. Core Statistical Principles

1. **Descriptive-First Hierarchy:** Every analytical dimension reports sample size ($n$), missingness ($n_{\text{missing}}$), completeness rate, **median**, **IQR ($Q_{75} - Q_{25}$)**, $Q_{25}$, $Q_{75}$, min, and max before optional mean, SD, or uncertainty intervals. Skewed durations and 1–5 ordinal ratings always prioritize **median and IQR**.
2. **Zero-Imputation Prohibition (Rubin, 1976; Donders et al., 2006):**
   - `NULL` values (skipped ratings, unlogged days, ungranted/locked/pruned Android telemetry, or migrated `v4`/`v5` sessions lacking V1.1 fields) are **NEVER coerced to `0.0`** or replaced by sample means.
   - All summary denominators exclude `NULL` rows (`n` = non-null count; `nMissing` = count of expected/candidate rows with `NULL`; `completenessRate = n / (n + nMissing)` when denominator $> 0$, else `NULL`).
   - Pre-V1.1 migrated `v4`/`v5` sessions are excluded from V1.1 study covariate denominators (`experiment-protocol.md §1`).
3. **Absolute Ban on Composite "Productivity Scores" (Goodhart, 1975; Campbell, 1979):**
   - Ember V1.1 **MUST NOT** compute, store, or display any weighted scalar "productivity score" (e.g., `78%`), readiness index, or composite efficiency grade.
   - All 10 R7 analytical dimensions and all 6 hybrid objective pillars are reported transparently as distinct descriptive quantities.
4. **Strictly Non-Causal & Idiographic Framing (Fisher et al., 2018):**
   - Every UI label and report summary must use purely descriptive/associational phrasing (e.g., *"observed co-variation"*, *"median difference across strata"*, *"associated with"*) and is prohibited from emitting causal claims (*"causes"*, *"proves"*, *"improves because"*, *"leads to"*).

---

## 2. Canonical `DescriptiveSummary` Contract & Estimators

Every metric emitted by S6 `AnalyticsEngine` conforms to:

```kotlin
data class DescriptiveSummary(
    val n: Int,
    val nMissing: Int,
    val completenessRate: Double?, // null if n + nMissing == 0
    val median: Double?,           // null if n == 0
    val iqr: Double?,              // null if n == 0
    val q25: Double?,              // null if n == 0
    val q75: Double?,              // null if n == 0
    val min: Double?,              // null if n == 0
    val max: Double?,              // null if n == 0
    val mean: Double?,             // null if n == 0
    val sd: Double?,               // sample SD (n - 1); null if n < 2
    val ciLow: Double?,            // null if n < 5 or variance == 0
    val ciHigh: Double?,           // null if n < 5 or variance == 0
    val note: String               // surfaces "insufficient_sample" when n < 5, AR(1) flag, etc.
)
```

### 2.1 Subgroup & Uncertainty Suppression Rule (`n < 5`)
- **Rule:** Whenever a metric or subgroup stratum has **$n < 5$** valid non-null observations:
  1. `ciLow` and `ciHigh` **MUST be `NULL`** (suppressed).
  2. Inferential claims and rank-correlation outputs **MUST be suppressed**.
  3. `note` **MUST include `"insufficient_sample"`** (and UI displays raw `n` alongside *"Insufficient sample ($n < 5$)"*).
- **Justification:** Grounded in **WWC Single-Case Standards** (Kratochwill et al., 2013: minimum $5$ data points per phase to separate level, trend, and variability) and bootstrap discrete-support limits ($n \le 4$ yields at most $\binom{2n-1}{n} \le 35$ unique empirical resamples, making quantile/CI estimates unstable and misleading).

---

## 3. Dimension-by-Dimension Analytical Specification (All 10 R7 Dimensions)

| # | R7 Dimension | Primary Estimators | Stratification / Grouping | Missingness & Edge-Case Handling |
|---|---|---|---|---|
| **1** | **Time Allocation** | Total & daily median/IQR `activeDurationMs` (min) by `tasks.categoryId`, `tasks.priority`, `sessions.hybridGoalTag`; horizontal segmented proportions | `Today \| Week \| Month` | Exclude unclosed active timers (`activeDurationMs == null`); never impute unlogged days as `0` minutes. |
| **2** | **Task Duration Distributions** | `DescriptiveSummary` of session `activeDurationMs` (min) overall and per task/category; counts by `timingMode` | Per task, category, `timingMode` | Arbitrarily short (`<1m`) and long (`>180m`) sessions included; `n < 5` suppresses CIs per task. |
| **3** | **Planned vs. Actual Time (RQ1)** | Signed error $E_i = \text{actual}_i - \text{expected}_i$ (min), absolute error $|E_i|$, ratio $R_i = \text{actual}_i / \text{expected}_i$, `DescriptiveSummary` | Difficulty `1..5`, prior task session count, category | Paired complete-case only (`expectedDurationMs != null && activeDurationMs != null`); track `nMissing` for omitted forecasts. |
| **4** | **Focus & Difficulty (RQ2, RQ3)** | Median, IQR, frequency distribution (`1..5`) for `focusRating` and `difficultyRating`; Kendall's $\tau_b$ & Spearman's $\rho$ with interruptions/breaks/phone exposure | `difficultyRating` strata, break presence | Strictly ordinal (Sullivan & Artino, 2013); skipped ratings counted in `nMissing`. |
| **5** | **Starting Energy & Energy Delta (RQ3)** | Median, IQR, distribution (`1..5`) of `startingEnergy` and `endingEnergy`; $\Delta E = \text{endingEnergy} - \text{startingEnergy}$ where both present | Low (`1..2`) vs. Mid (`3`) vs. High (`4..5`) starting energy; morning/afternoon/evening windows | $\Delta E$ is `NULL` if either endpoint is `NULL`; strata with $n < 5$ suppress CIs. |
| **6** | **Task Outcomes (R4, R5)** | Counts and proportions across `PROGRESSED`, `COMPLETED_TASK`, `BLOCKED`, `ABANDONED`, `PAUSED_FOR_LATER`; session count per parent task | Per outcome level & parent task | Migrated `v4`/`v5` sessions (`outcome == null`) tracked in `nMissing`. |
| **7** | **Phone-Usage Exposure (RQ2)** | `DescriptiveSummary` of session `exposureMs` (min) and `pickupOrSwitchCount`; stratified `focusRating` by zero/low/high exposure; optional work-utility allowlist reported transparently alongside raw device union | `coverageStatus` (`VERIFIED_COMPLETE`, `PARTIAL`), allowlist on/off | **`NULL`** whenever `UNAVAILABLE_*`; **`0L`** only if `VERIFIED_COMPLETE` with zero overlap (`UsageCorrelation`). |
| **8** | **Opportunity Cost (RQ4)** | Logged `activeDurationMs` vs. `available_time_entries.availableMinutes` (utilization proportion) and overlapping `UsageDayData.observedForegroundMs` vs. unscheduled capacity | Day & week windows | Requires non-null `availableMinutes` for utilization denominator; `NULL` budget days excluded from ratio denominator. |
| **9** | **Weekly & Monthly Patterns (RQ3, RQ4)** | Weekly/monthly medians, IQRs, weekday vs. weekend splits, and rolling 7-day summaries across active days | ISO week, calendar month, weekday/weekend | Marked `REST_DAY`/`ILLNESS_DAY` in `daily_checkins` shown distinctly; never averaged as `0m` active days. |
| **10** | **Data Completeness (RQ5)** | Active-day rate, item-level `completenessRate` for every optional covariate, and Android telemetry coverage breakdown (`CoverageReason`) | `Today \| Week \| Month`, Days 1–5 vs. 6–30 | Explicitly audits MNAR gaps and Days 30 / 44 / 58 / 72 adequacy thresholds. |

---

## 4. Associational Tests, Autocorrelation Diagnostics & Uncertainty Intervals

### 4.1 Tie-Aware Rank Correlation (`Kendall's tau-b` & `Spearman's rho`)
Because `focusRating`, `difficultyRating`, `startingEnergy`, and `endingEnergy` take integer values in `{1..5}`, paired series exhibit heavy ties. Standard unadjusted correlation tests distort variance on tied small samples.
- **Primary Associational Estimator:** **Kendall's $\tau_b$**, which explicitly adjusts the denominator for ties in $X$ ($T$) and $Y$ ($U$):
  $$\tau_b = \frac{P - Q}{\sqrt{(P + Q + T)(P + Q + U)}}$$
  where $P$ = concordant pairs, $Q$ = discordant pairs, $T$ = pairs tied only in $X$, and $U$ = pairs tied only in $Y$.
- **Secondary Rank Estimator:** **Spearman's $\rho$** computed as Pearson correlation on midranks (average ranks for ties).
- **Minimum Sample Gate:** Both $\tau_b$ and $\rho$ are computed **only when complete paired $n \ge 5$** (otherwise suppressed with `"insufficient_sample"`).

### 4.2 Serial Autocorrelation Check ($\text{AR}(1)$)
Repeated N-of-1 observations violate the i.i.d. assumption (McDonald et al., 2017). For every ordered daily or session time series ($n \ge 10$):
1. Compute **lag-1 sample autocorrelation** $r_1$ on mean-centered series $e_t = y_t - \bar{y}$:
   $$r_1 = \frac{\sum_{t=2}^{n} (e_t)(e_{t-1})}{\sum_{t=1}^{n} e_t^2}$$
2. Compute **Durbin-Watson statistic** $d$:
   $$d = \frac{\sum_{t=2}^{n} (e_t - e_{t-1})^2}{\sum_{t=1}^{n} e_t^2} \approx 2(1 - r_1)$$
3. **Diagnostic Threshold:** When $|r_1| > 2 / \sqrt{n}$ (or $d < 1.5$ or $d > 2.5$ on ordered daily residuals), flag `autocorrelation_present` in `note` and rely strictly on block-resampling uncertainty rather than naive i.i.d. intervals.

### 4.3 Block-Bootstrap Confidence / Uncertainty Intervals
To construct 95% uncertainty intervals (`ciLow`, `ciHigh`) for within-person medians, means, or correlation estimates without assuming normality or independence:
- Use a **Moving-Block Bootstrap** (Künsch, 1989, DOI: `10.1214/aos/1176347265`) or **Stationary Bootstrap** with random geometric block lengths (Politis & Romano, 1994, DOI: `10.1080/01621459.1994.10476870`) preserving short-range serial dependence.
- **Deterministic Parameters (for reproducible Kotlin `AnalyticsEngine` tests):**
  - Default block length $b = \max(1, \lfloor n^{1/3} \rfloor)$ when $|r_1| \le 2/\sqrt{n}$, or $b = \max(2, \lceil n^{1/3} \cdot (1 + |r_1|) \rceil)$ when serial correlation is flagged.
  - Resample $B = 2{,}000$ bootstrap replicates using a fixed deterministic PRNG seed in unit/verification suites so `ciLow`/`ciHigh` are reproducible and percentile-based (`2.5th`, `97.5th`).
  - Suppress (`ciLow = null, ciHigh = null`) whenever $n < 5$ or all values are identical ($\text{IQR} = 0$ and $\text{SD} = 0$).

---

## 5. Reactivity & Sensitivity Analyses

1. **Early Self-Monitoring Reactivity Check (Days 1–5 vs. Days 6–30):**
   - Compare medians, IQRs, and completeness rates between **Days 1–5** and **Days 6–30+** for `activeDurationMs`, `focusRating`, `expectedDurationMs` error ($E, R$), and `exposureMs` (McCambridge et al., 2014).
   - Report whether excluding Days 1–5 materially shifts point medians or correlation signs before interpreting full-window patterns.
2. **Telemetry Coverage Sensitivity:**
   - Compare `RQ2` associations across `VERIFIED_COMPLETE` sessions alone vs. `VERIFIED_COMPLETE + PARTIAL` sessions, and with vs. without any configured work-utility package allowlist.
3. **Timing Mode Sensitivity:**
   - Separate `COUNTDOWN`, `OPEN_STOPWATCH`, and `MANUAL_LOG` sessions in sensitivity summaries to inspect whether retroactive manual logs differ in duration or rating distribution from live-timed sessions.
