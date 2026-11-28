# Android Phone-Usage Integration & Session Correlation (Sprint S5)

- **Collection Pipeline:** Reuses `v0.5.0`'s verified `UsageStore`, `UsageRules`, `UsageBackground`, and `AndroidUsageReader` (`PACKAGE_USAGE_STATS`, explicit Settings opt-in).
- **V1.1 Screen & Keyguard Extensions:**
  - `UsageModels.kt` & `AndroidUsageReader.kt`: map `SCREEN_INTERACTIVE (15)`, `SCREEN_NON_INTERACTIVE (16)`, `KEYGUARD_SHOWN (17)`, and `KEYGUARD_HIDDEN (18)`.
  - `UsageRules.kt`: `SCREEN_NON_INTERACTIVE` and `KEYGUARD_SHOWN` cleanly close open foreground activity episodes so locked/screen-off intervals never inflate exposure tails.
- **Session Correlation (`domain/UsageCorrelation.kt`):**
  - `correlateSession()` clips observed foreground intervals to `[sessionStartMs, sessionEndMs]`, counts app switches (`pickupOrSwitchCount`), and supports optional work-utility package allowlists.
  - Enforces strict `NULL != 0`: returns `exposureMs = null` under `UNAVAILABLE_NO_PERMISSION`, `UNAVAILABLE_LOCKED`, or `UNAVAILABLE_NO_DATA`, and `0L` only when telemetry covered the session window (`VERIFIED_COMPLETE` or `PARTIAL`).
- **Study Retention Guard (`data/UsageStore.kt`):** While an `ExperimentConfigRecord` with `status == ACTIVE` exists, retention extends back to `minOf(30d cutoff, activeExperimentStartDate)` so extended 30+14+14+14 day studies retain Days 1–72 exposure.
- **External Blocker B2:** Verified offline via Robolectric + unit tests (`UsageCorrelationTest`); live on-device OEM `UsageStatsManager` validation requires a physical Android device over ADB.
