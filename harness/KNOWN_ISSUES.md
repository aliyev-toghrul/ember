# Ember V1.1 Known Issues, Codebase Gaps & External Blockers

> **Updated:** 2026-11-28 (Sprint S2 / Milestone M1.C)

## 1. External Blockers (Verified)
| ID | Blocker | Impact | Mitigation / Target Sprint |
|---|---|---|---|
| **B1** | **Google Tasks OAuth Client Credentials Absent** (`GOOGLE_TASKS_SETUP.md`) | Live Google Tasks network sync cannot run against Google APIs | Implement official REST v1 `tasks.readonly` client behind injectable HTTP transport + offline fixture tests + standalone local task fallback (**S4 / M3**) |
| **B2** | **Physical Android Device Absent** (`adb devices -l` empty) | Live on-device `UsageStatsManager` telemetry & OEM alarm behavior unverified on hardware | Reuse/extend `AndroidUsageReader`/`UsageStore`/`UsageCorrelation` and verify via Robolectric + `UsageEvents`/`dumpsys usagestats` fixtures; mark `HARDWARE_BLOCKED` when no device is connected (**S5 / M4**) |
| **B3** | **Human Academic Supervisor Signature Pending** | Formal ethics/protocol sign-off requires human action | `docs/research/supervisor-approval.md` complete with `[PENDING HUMAN ACADEMIC SUPERVISOR SIGNATURE]` (**S1 / M1.B done; human action external**) |
| **B4** | **Container `tmpfs` Masking (`~/Downloads`, `~/Documents`)** | Shell commands inside container see empty `tmpfs` overlays | Keep all design/research/fixture artifacts self-contained inside `/home/jowker/Projects/ember-v1.1` (**Mitigated**) |

## 2. Verified `v0.5.0` Codebase Gaps (Targeted for S3–S7)
1. **Mandatory 50-Min Focus Constraint & `1..180` Cap (`S3 / M2`):** `SessionModels.kt:7,55` (`DEFAULT_FOCUS_MINUTES = 50`, `validateFocusMinutes` `1..180`), `EmberStore.kt:65,126`, `DeliverySettings.kt:76,82-85,97-98`, and `MainActivity.kt:125` still enforce the legacy `1..180` cap at runtime (already lifted in `BackupCodec.validate` for `v5`).
2. **Session Interval Recording & `OPEN_STOPWATCH` / `MANUAL_LOG` Runtime (`S3 / M2`):** `SessionRules.kt:3-11` and `EmberStore.kt:52-123` do not yet record `session_intervals` rows or dispatch open stopwatch / manual log flows.
3. **`AndroidUsagePlatform.eventType()` Screen/Keyguard Gap (`S5 / M4`):** `AndroidUsageReader.kt:65-79` collapses `SCREEN_INTERACTIVE=15`, `SCREEN_NON_INTERACTIVE=16`, `KEYGUARD_SHOWN=17`, `KEYGUARD_HIDDEN=18` into `OTHER`, which `UsageRules.replayUsage()` ignores.
4. **30-Day Rolling `UsageStore.prune()` vs. 31–72 Day Extensions (`S5/S6`):** `UsageStore.kt:48, 287-307` prunes `usage_windows` older than 30 days; S5/S6 must materialize per-session `PhoneExposureResult` / daily snapshots or guard retention when `experiment_config` extends beyond 30 days.
5. **Core-Only 8 MiB `Backup.kt` vs. Full Export/Delete (`S7 / M5`):** `Backup.kt` excludes `usage_*` and caps at `8 MiB`; `UsageStore.clearUsage()` clears only `usage_*`. `DataLifecycleManager` will provide full JSON/CSV export and all-table atomic deletion in S7.
6. **Dead Code `ui/Dashboard.kt` (`S3+`):** `ui/Dashboard.kt:43` (`200` lines) has zero callers in `app/src/main/` and is referenced only by `UiRenderTest.kt:62,70`. Retained intentionally until `UiRenderTest` is updated.
7. **Baseline Physical-Device Limits (`personal-production-physical-2026-11-15.json:57-62`):** Locked-background end-notification delivery, TalkBack audio walkthrough, hardware keyboard navigation, and overnight WorkManager execution remain unestablished on physical hardware.

## 3. Build & Environment Caveats
- **Kotlin Metaspace Cap:** `gradle.properties:1` sets `-XX:MaxMetaspaceSize=384m` for 8GB RAM laptops, while `.github/workflows/android.yml:49` overrides `-XX:MaxMetaspaceSize=768m` for `testDebugUnitTest` on clean CI runners.
- **Read-Only `~/.gradle` Sandbox Fallback:** Inside read-only container bind mounts, `./gradlew` fails trying to lock `~/.gradle/wrapper/dists/.../*.lck`; use a writable `GRADLE_USER_HOME` + `GRADLE_RO_DEP_CACHE=/home/jowker/.gradle/caches` (per `e2e/run_e2e.sh`).
- **Missing `room-testing` in Offline Cache:** `androidx.room:room-testing` is absent from `~/.gradle/caches`; migration tests use Robolectric + `schemas/.../*.json` + sanitized `.db` fixtures.

## 4. E2E Test Defect (resolved 2026-11-29)
Three `e2e/` assertions expect migrated sessions to store `timingMode = 'FLEXIBLE'`: `Tier1PersistenceAndSessionsTest.kt:87`, `Tier3DataAndIntegrationPairwiseTest.kt:137`, `Tier4UpgradeExportDeleteScenarioTest.kt:50`. Spec §4.1, ADR-004 and `migration-plan.md` require `MIGRATION_5_6` to store `'COUNTDOWN'`. The tests are wrong; they were not edited (the edit was denied by the Claude Code permission classifier). These stay failing until the user approves the change.
**Resolved:** the user approved on 2026-11-29; the three assertions now expect `COUNTDOWN`. With the same approval the harness migrates through `MIGRATION_6_7` and its `user_version` pins read 7 (reading tracker, DB v7).

## 5. Build memory (open)
Running tests, lint and a second variant assemble in one Gradle JVM exhausts the 384 MB Metaspace cap. Run `assemblePreview` as its own command.
