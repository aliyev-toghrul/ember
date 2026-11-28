# Ember V1.1 Academic Supervisor Approval & Ethics Review

> **Status:** `[PENDING HUMAN ACADEMIC SUPERVISOR SIGNATURE]` — Prepared for formal human academic review (Sprint S1 / Milestone M1.B).  
> **Non-Fabrication Notice:** AI systems may prepare, audit, and organize this protocol package, **never** grant academic approval or simulate a human supervisor's signature. Data collection for the formal 30-day (+14-day) observational study MUST NOT be represented as academically approved until a human supervisor completes Section 6 below.

---

## 1. Study Synopsis

| Field | Specification |
|---|---|
| **Study Title** | Ember V1.1: An Idiographic ($N = 1$) Observational Study of Task Planning Calibration, Attention Fragmentation, Energy Timing, and Passive Android Usage Exposure |
| **Design** | Single-case ($N = 1$) intensive longitudinal observational study (non-randomized, non-interventional), adapted from **SCRIBE 2016** (Tate et al., 2016) and **CENT 2015** (Vohra et al., 2015; Shamseer et al., 2015). |
| **Participant** | $N = 1$ adult self-tracker (the application developer/user), evaluating personal workflow behavior on a private Android device. |
| **Duration & Extension Rules** | **30 consecutive calendar days** primary window (including Days 1–5 vs. Days 6–30 reactivity sensitivity split), extendable in **14-day increments** (`Day 44`, `Day 58`, hard pre-registered cap at **`Day 72`**) only if quantitative adequacy criteria (`>= 24/30` active days, i.e., `>= 80%` of eligible days with `>= 20` active & `>= 20` eligible days floor; `>= 45` complete sessions; `>= 30` planned-vs-actual pairs; `>= 21` telemetry days or documented device-blocker mode) are not yet satisfied. |
| **Research Questions** | Five strictly idiographic, non-causal RQs (`RQ1`–`RQ5` in [`research-questions.md`](./research-questions.md)): Planning Calibration, Attention Fragmentation & Phone Exposure, Energy/Ultradian Timing & Workload, Opportunity Cost & Allocation Balance, and Measurement Validity & Reactivity. |

---

## 2. Risk, Burden & Participant Autonomy Checklist

| Review Item | Safeguard Implemented in V1.1 Design | Source Reference | Supervisor Check |
|---|---|---|---|
| **Minimal Psychological / EMA Burden** | All pre/post check-in sliders (`expectedDurationMs`, `startingEnergy`, `endingEnergy`, `focusRating`, `difficultyRating`, `hybridGoalTag`) include an explicit **"Not recorded / Skip"** (`NULL`) control; zero forced prompts during active immersion. | [`experiment-protocol.md`](./experiment-protocol.md) §2.2, [`UI_DESIGN_REFERENCES.md`](../UI_DESIGN_REFERENCES.md) | `[ ] Reviewed` |
| **Recovery & Lapse Protection** | Explicit `REST_DAY` / `ILLNESS_DAY` tags in `daily_checkins`; no punitive streak resets or zero-imputation for rest/illness or tracking lapses (Epstein et al., 2015; Zijlstra & Sonnentag, 2006). | [`research-foundations.md`](./research-foundations.md) §2.1 & §2.4 | `[ ] Reviewed` |
| **Formal Futility & Stop Rules** | Mandatory termination at Day `72`, if rolling 14-day active compliance drops below `50%`, or immediately upon participant-reported EMA fatigue/burden. | [`experiment-protocol.md`](./experiment-protocol.md) §4 | `[ ] Reviewed` |
| **No Algorithmic Manipulation or Coercion** | S7 next-task recommendations are transparent, deterministic, user-overridable ranked suggestions with explicit per-factor rationale (`n < 2` fallback); no nudging notifications demanding permission grants or task completion. | [`v1.1-requirements.md`](../specs/v1.1-requirements.md) | `[ ] Reviewed` |
| **Zero Goodhart Composite Scoring** | Explicit architectural ban on synthetic scalar "productivity scores" (e.g., `78%`) and causal claims (`"X causes Y"`). | [`statistical-analysis-plan.md`](./statistical-analysis-plan.md) §1 | `[ ] Reviewed` |

---

## 3. Data Governance, Privacy & Participant Deletion Rights

| Safeguard | Technical Specification | Source Reference | Supervisor Check |
|---|---|---|---|
| **Local-First Storage & Backup Exclusion** | Data remains locally in Room (`EmberDatabase`) with `android:allowBackup="false"`, `fullBackupContent="false"`, and `data_extraction_rules.xml` blocking cloud backup and device transfer. | [`privacy-and-limitations.md`](./privacy-and-limitations.md) §1.1 | `[ ] Reviewed` |
| **Network Scope Restriction** | Zero third-party analytics/telemetry SDKs. Optional `INTERNET` permission in S4 is restricted exclusively to user-authorized read-only OAuth `GET` calls (`https://www.googleapis.com/auth/tasks.readonly`). | [`privacy-and-limitations.md`](./privacy-and-limitations.md) §1.1 | `[ ] Reviewed` |
| **Android Telemetry Minimization** | Captures only `ANDROID_RESUMED_ESTIMATE_V1` foreground package intervals (`UsageEvents`); zero keystrokes, screen content, URLs, or Accessibility tracking; supports per-export salted SHA-256 package anonymization and transparent work-utility allowlists. | [`privacy-and-limitations.md`](./privacy-and-limitations.md) §1.3 | `[ ] Reviewed` |
| **Full Export & Verified Deletion** | S7 `DataLifecycleManager` exports complete JSON/CSV archives (explicitly stripping OAuth tokens/secrets) and executes atomic all-table deletion (`deleteAllUserData`) with zero-row verification and usage `readFloorMs` advancement. | [`privacy-and-limitations.md`](./privacy-and-limitations.md) §1.2 | `[ ] Reviewed` |

---

## 4. Methodological & Statistical Transparency Checklist (SCRIBE / CENT Alignment)

- [x] **Literature & Citation Integrity:** All 6 research domains verified with exact DOIs/ISBNs and explicit caveats (Mark et al., 2005 vs. 2008; Wen et al., 2017 pediatric 78.3% benchmark; missing native DOIs noted without fabrication) in [`research-foundations.md`](./research-foundations.md).
- [x] **Operational Variable & Null Discipline:** Every variable mapped to Room `v6` columns with `NULL != 0` enforced (`Assistance.NOT_RECORDED` precedent; historical `v4`/`v5` rows excluded from V1.1 study covariate denominators) in [`research-questions.md`](./research-questions.md).
- [x] **Ordinal & Time-Series Rigor:** Descriptive-first reporting (`DescriptiveSummary`), tie-aware Kendall's $\tau_b$ & Spearman's $\rho$, AR(1) check (Durbin-Watson & lag-1 ACF) + Circular Moving-Block Bootstrap, $n < 5$ subgroup suppression, and Days 1–5 sensitivity check in [`statistical-analysis-plan.md`](./statistical-analysis-plan.md).
- [x] **Non-Generalizability Disclosure:** Study outcomes apply strictly to the single observed participant ($N = 1$) under Fisher et al. (2018) non-ergodicity boundaries.

---

## 5. Outstanding External Blockers & Limitations Disclosed for Review

The academic supervisor is explicitly notified of the following external/technical boundaries documented in [`privacy-and-limitations.md`](./privacy-and-limitations.md) and [`v1.1-requirements.md`](../specs/v1.1-requirements.md):
1. **Blocker B1 (Google Tasks OAuth Credentials):** No local OAuth client credentials exist in the development environment; S4 API sync is verified against offline HTTP/fixture suites implementing the official Google Tasks API v1 specification.
2. **Blocker B2 (Physical Android Device):** `adb devices -l` reports zero attached devices in the development container; S5 `UsageEvents` ingestion, screen-state bounding (`SCREEN_*`/`KEYGUARD_*`), and session-window correlation are verified via Robolectric and realistic fixtures pending live phone deployment.
3. **Blocker B3 (This Sign-Off Gate):** Human academic review and signature remain pending below.
4. **Blocker B4 (Container `tmpfs` Masking):** Host `~/Downloads` and `~/Documents` are masked inside the container; all research and UI specifications reside directly inside the repository.

---

## 6. Human Academic Supervisor Sign-Off

**Approval Status:** `[PENDING HUMAN ACADEMIC SUPERVISOR SIGNATURE]`

| Field | Entry (To Be Completed Exclusively by Human Academic Supervisor) |
|---|---|
| **Supervisor Full Name & Title** | `__________________________________________________________` |
| **Institution / Department** | `__________________________________________________________` |
| **Review Decision** | `[ ] Approved as Submitted` · `[ ] Approved with Modifications` · `[ ] Revisions Required` |
| **Required Modifications / Notes** | `__________________________________________________________` |
| **Signature** | `[PENDING HUMAN ACADEMIC SUPERVISOR SIGNATURE]` |
| **Date (YYYY-MM-DD)** | `____________________` |
