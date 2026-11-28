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
    val ciLow: Double?,            // null if n < 5, SD == 0, IQR == 0 (median), or bootstrap_degenerate
    val ciHigh: Double?,           // null if n < 5, SD == 0, IQR == 0 (median), or bootstrap_degenerate
    val note: String               // surfaces "insufficient_sample", "zero_variance", "zero_iqr_skew", "bootstrap_degenerate", "autocorrelation_present", etc.
)
```

- **Deterministic Quantile Estimator (R-7 Linear Interpolation):** All sample quantiles (`q25`, `median`, `q75`) and §4.3 bootstrap percentile bounds (`[q_{0.025}, q_{0.975}]`) MUST use **R-7 linear interpolation** (`p * (m - 1)`): given a sorted ascending array $x_0 \le x_1 \le \dots \le x_{m-1}$ of length $m \ge 1$ and probability $p \in [0, 1]$, compute $h = p \cdot (m - 1)$, $lo = \lfloor h \rfloor$, $hi = \lceil h \rceil$, and $f = h - lo$, returning $q_p = x_{lo} + f \cdot (x_{hi} - x_{lo})$.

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
- **Minimum Sample Gate:** Both $\tau_b$ and $\rho$ are computed **only when complete paired $n \ge 5$** (otherwise suppressed as `null` with `"insufficient_sample"` in `note`).
- **Zero-Variance / Tie-Exhaustion Guard:** If all non-null values in $X$ or all non-null values in $Y$ are identical (zero rank variance / tie exhaustion where $(P + Q + T)(P + Q + U) = 0$ in $\tau_b$, or midrank variance $= 0$ in $\rho$), suppress $\tau_b = \text{null}$ and $\rho = \text{null}$ (never `Double.NaN` or `0.0`) and append `"zero_variance"` to `note`.

### 4.2 Serial Autocorrelation Check ($\text{AR}(1)$)
Repeated N-of-1 observations violate the i.i.d. assumption (McDonald et al., 2017). Order & gap handling are defined strictly by series domain:
- **Series Ordering & Gap Handling:**
  - **Session-ordered series:** Order valid non-null sessions chronologically by `startedAtMs` (tie-breaking deterministically by `id`), indexed $t = 1, \dots, n$. Form adjacent pairs $(e_t, e_{t-1})$ for $t = 2, \dots, n$; requires $n \ge 10$ valid sessions.
  - **Daily calendar series:** Index by civil `date` (`YYYY-MM-DD`). Mean-center across all $n$ present non-null days ($e_t = y_t - \bar{y}$), and form lag-1 pairs strictly across **consecutive calendar days** $S_{\text{pairs}} = \{(t-1, t) : y_{t-1} \ne \text{null} \land y_t \ne \text{null} \land \text{date}(t) = \text{date}(t-1) + 1\text{ day}\}$. **Never bridge across missing/unlogged or `REST_DAY`/`ILLNESS_DAY` gaps.** Requires $m = |S_{\text{pairs}}| \ge 10$ valid consecutive-calendar-day pairs to estimate daily $r_1$ and $d$.
- **Estimators:**
  1. **Contiguous series** (session-ordered series with $n \ge 10$, or gap-free daily series where $m = n - 1 \ge 9$, though daily still requires $m \ge 10$): compute on $e_t = y_t - \bar{y}$:
     $$r_1 = \frac{\sum_{t=2}^{n} e_t e_{t-1}}{\sum_{t=1}^{n} e_t^2}, \qquad d = \frac{\sum_{t=2}^{n} (e_t - e_{t-1})^2}{\sum_{t=1}^{n} e_t^2}$$
  2. **Gapped daily calendar series** ($m = |S_{\text{pairs}}| < n - 1$ with $m \ge 10$): use the pair-matched energy denominator $D_{\text{pairs}} = \frac{1}{2}\sum_{(t-1,t)\in S_{\text{pairs}}} (e_t^2 + e_{t-1}^2)$ so omitted calendar gaps neither bridge lags nor artificially deflate $d$ toward $0$:
     $$r_1 = \frac{\sum_{(t-1,t)\in S_{\text{pairs}}} e_t e_{t-1}}{D_{\text{pairs}}}, \qquad d = \frac{\sum_{(t-1,t)\in S_{\text{pairs}}} (e_t - e_{t-1})^2}{D_{\text{pairs}}}$$
- **Zero-Variance Guard:** If all valid values in the series are identical ($\sum_{t=1}^{n} e_t^2 = 0$ or $D_{\text{pairs}} = 0$), suppress $r_1 = \text{null}$ and $d = \text{null}$ (never `Double.NaN` or `0.0`), keep `autocorrelation_present = null`, and append `"zero_variance"` to `note`.
- **Small-$n$ Sample Gate ($n < 10$ or $m < 10$):** When a session series has $n < 10$ or a daily calendar series has $m < 10$ valid consecutive pairs, do not estimate $r_1$ or $d$ ($r_1 = \text{null}, d = \text{null}$) and keep `autocorrelation_present = null`.
- **Diagnostic Trigger Rule:** Note that $d \approx 2(1 - r_1)$ is an asymptotic large-$n$ approximation that can diverge on small-$n$ boundary spikes (e.g., $n = 10$ extreme endpoints where $|r_1| \le 2/\sqrt{n}$ while $d < 1.5$). Define the primary boolean trigger deterministically as:
  $$\text{autocorrelation\_present} = \left(|r_1| > \frac{2}{\sqrt{k}}\right) \lor (d < 1.5) \lor (d > 2.5)$$
  where $k = n$ for contiguous session series and $k = m$ for gapped daily series. When `true`, append `"autocorrelation_present"` to `note` and rely strictly on block-resampling uncertainty rather than naive i.i.d. intervals.

### 4.3 Canonical Block-Bootstrap Confidence / Uncertainty Intervals
To construct 95% uncertainty intervals (`ciLow`, `ciHigh`) for within-person medians or correlation estimates without assuming normality or independence, `AnalyticsEngine` uses **one canonical deterministic algorithm** (Künsch, 1989, DOI: `10.1214/aos/1176347265`):
- **Algorithm:** **Circular Moving-Block Bootstrap** over the chronologically ordered series of length $n$ (for paired correlations, resample aligned $(x_i, y_i)$ pairs in chronological order). Concatenate $\lceil n / b \rceil$ contiguous blocks of length $b$ with circular index wrapping `(start + j) % n` ($j \in \{0, \dots, b - 1\}$), then truncate the concatenated resample to exact length $n$.
- **Deterministic Block Length $b$:**
  - **Univariate series:** When $n \in [5, 9]$ (or `autocorrelation_present == null` / `false`), fix $b = \max(1, \lfloor \operatorname{cbrt}(n) \rfloor)$ using exact integer cube-root floor ($b = 1$ for $n \in [5, 7]$ and $b = 2$ for $n \in [8, 9]$). When `autocorrelation_present == true` (triggered by $|r_1| > 2/\sqrt{k}$, $d < 1.5$, or $d > 2.5$), fix $b = \max(2, \lceil \operatorname{cbrt}(n) \cdot (1 + |r_1|) \rceil)$.
  - **Paired $(X, Y)$ correlation series:** When $n \in [5, 9]$, fix $b = \max(1, \lfloor \operatorname{cbrt}(n) \rfloor)$. When $n \ge 10$, evaluate §4.2 separately on $X$ and $Y$; if **either** series triggers `autocorrelation_present == true`, set $r_{1,\text{pair}} = \max(|r_{1,X}|, |r_{1,Y}|)$ (using whichever $r_1$ is non-null, or `0.0` if $d$ triggered without a non-null $r_1$) and fix $b = \max(2, \lceil \operatorname{cbrt}(n) \cdot (1 + r_{1,\text{pair}}) \rceil)$; otherwise fix $b = \max(1, \lfloor \operatorname{cbrt}(n) \rfloor)$.
- **Deterministic Resampling & Percentiles:** Draw $B = 2{,}000$ bootstrap replicates using Kotlin's built-in deterministic PRNG `kotlin.random.Random(42L)` (`nextInt(n)` for each block's `start` index), and report 95% percentile bounds `[q_{0.025}, q_{0.975}]` (`ciLow`, `ciHigh`) via §2 **R-7 linear interpolation** (`p * (m - 1)` over the sorted valid replicate array of length $m$).
- **Suppression, Skewed Ordinal Streak & Degenerate Replicate Guards:**
  1. If $n < 5$: suppress `ciLow = null, ciHigh = null` and include `"insufficient_sample"` in `note`.
  2. If all values in a univariate series—or all values in $X$ or $Y$ of the observed pair—are identical ($\text{SD} = 0$, hence $\text{IQR} = 0$): suppress `ciLow = null, ciHigh = null` and append `"zero_variance"` to `note`.
  3. If $\text{IQR} = 0$ while $\text{SD} > 0$ (skewed discrete/ordinal concentration where $\ge 50\%$ of observations tie at the median, e.g., `[4,4,4,4,4,4,4,5]`): suppress median `ciLow = null, ciHigh = null` (never emit a deceptive zero-width `[4.0, 4.0]` median CI) and append `"zero_iqr_skew"` to `note`, while retaining `median`, `iqr = 0.0`, `min`, `max`, `mean`, and `sd`.
  4. **Degenerate / `zero_variance` correlation bootstrap replicates:** When a resampled $(X^*, Y^*)$ pair yields `null` (`zero_variance` per §4.1), exclude that `null` replicate from the sorted percentile array (NEVER insert `Double.NaN` or `0.0`). If $m \ge 1{,}000$ valid replicates remain, compute `[q_{0.025}, q_{0.975}]` via R-7 interpolation on those $m$ valid replicates; if fewer than `1,000` ($< 50\%$ of $B = 2{,}000$) valid replicates remain, suppress `ciLow = null, ciHigh = null` and append `"bootstrap_degenerate"` to `note`.

---

## 5. Reactivity & Sensitivity Analyses

1. **Early Self-Monitoring Reactivity Check (Days 1–5 vs. Days 6–30):**
   - Compare medians, IQRs, and completeness rates between **Days 1–5** and **Days 6–30+** for `activeDurationMs`, `focusRating`, `expectedDurationMs` error ($E, R$), and `exposureMs` (McCambridge et al., 2014).
   - Report whether excluding Days 1–5 materially shifts point medians or correlation signs before interpreting full-window patterns.
2. **Telemetry Coverage Sensitivity:**
   - Compare `RQ2` associations across `VERIFIED_COMPLETE` sessions alone vs. `VERIFIED_COMPLETE + PARTIAL` sessions, and with vs. without any configured work-utility package allowlist.
3. **Timing Mode Sensitivity:**
   - Separate `COUNTDOWN`, `OPEN_STOPWATCH`, and `MANUAL_LOG` sessions in sensitivity summaries to inspect whether retroactive manual logs differ in duration or rating distribution from live-timed sessions.
