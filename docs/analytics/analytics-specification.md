# Ember V1.1 Analytics & Local Q&A Specification (Sprint S6)

- **Core Engine:** `domain/AnalyticsModels.kt` & `domain/AnalyticsEngine.kt` implement `docs/research/statistical-analysis-plan.md` verbatim in pure JVM Kotlin:
  - `DescriptiveSummary` with R-7 linear interpolation quantiles, `n`, `nMissing`, `completenessRate`, median, IQR, mean, SD, and deterministic Circular Moving-Block Bootstrap (`B = 2000`, `Random(42L)`) 95% intervals.
  - `n < 5` suppresses CIs and rank correlations (`"insufficient_sample"`); `zero_variance`, `zero_iqr_skew`, and `bootstrap_degenerate` (`< 1,000` valid replicates) prevent deceptive bounds.
  - Tie-aware Kendall's $\tau_b$ and midrank Spearman's $\rho$; gap-safe daily AR(1) / Durbin-Watson never bridges unlogged, rest, or illness days.
  - Covers all 10 R7 dimensions: Time Allocation, Task Duration Distributions, Planned vs. Actual Time, Focus & Difficulty, Starting Energy & $\Delta E$, Task Outcomes, Phone-Usage Exposure, Opportunity Cost, Weekly & Monthly Patterns, and Data Completeness + 30+14d Experiment Adequacy (`A1`–`A4` + Days 1–5 vs. 6+ reactivity split).
- **Local-First Q&A (`domain/AskEmberEngine.kt`):** Deterministic offline question answering over real Room records (`sessions`, `tasks`, `completions`, `usage_*`), reporting exact date range, source table, `n`, and explicit limitations with zero network traffic.
- **UI Panel (`ui/AnalyticsScreen.kt`):** Accessible via one tap on the bottom navigation **Stats** tab (`Today | Stats | Progress | Recall`) or Today's **Analytics** button, organized into `Overview`, `All 10 Stats`, `30d Study`, and `Ask Ember` views with zero synthetic productivity scores and zero causal claims.
