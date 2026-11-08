# EMBER execution ledger

Plan: docs/superpowers/plans/2026-10-21-ember.md

- Design approved; user phone: Infinix Hot 50 Pro, reported version 14.5.0.
- Daily completion/reset rule explicitly confirmed.
- Pre-flight: domain models feed storage and all screens; backup snapshot reuses the same records. No interface conflicts.
- Implement inline; fresh whole-app review before delivery. No Git repository existed at start.
- Resource constraint: about 1.1 GiB available memory at start, swap nearly full; one worker, 640 MiB Gradle heap, in-process Kotlin compiler, no emulator until memory allows.
- Task 1: build foundation, SDK and wrapper created. Initial RED: standalone Kotlin compilation of written tests failed on absent records/statistics/backup implementation (`.tooling/domain-red.log`). Pure rules subsequently implemented; focused JUnit run passed the original 21 tests.
- Task 2: Room, snapshot validation and ViewModel implemented. Focused review RED: two newly added incomplete-backup rejection tests failed while the other 21 tests passed (`.tooling/review-red.log`). Required all four backup envelope fields to address the issue; full GREEN pending.
- Task 3: screens implemented; native Robolectric rendering test added. First Gradle compile captured sources before MainActivity was written, so test compilation failed on the absent compiled activity. Full rebuild now includes all screens.
- Review fixes: refuse incomplete JSON backups; preserve minimum dashboard content height with scrolling fallback in short/large-font windows; leaderboard uses one scrolling list; existing editor waits for persisted record; restored unsaved note no longer overwritten at composition.
- Delivery checks in progress: testDebugUnitTest, lintDebug, assembleDebug. Physical phone not connected; no claim of on-device validation.

- Tasks 1–4: complete. Final command `./gradlew assembleDebug testDebugUnitTest lintDebug --no-daemon --max-workers=1` succeeded; 29 tests passed, lint 0 errors. API-27 style removed, dark system bars forced, and modern/legacy OS backup exclusions aligned. APK v2 signature and zip alignment verified; artifact and exact warning details recorded in docs/verification.md. Six previews inspected/generated; no physical-device testing or publication.

## 2026-10-22 — 0.2 planning only

- User approved focus/reminder direction, changed default focus to 50 minutes,
  and requested deeper research plus final scope/method choice before building.
- Revised spec: docs/superpowers/specs/2026-10-22-ember-v02-design.md.
- Research: docs/superpowers/research/2026-10-22-ember-v02-research.md.
- Implementation plan: docs/superpowers/plans/2026-10-22-ember-focus-reminders.md;
  8 core tasks plus optional Q quick note / N delivery check / B voluntary break.
- Plan self-review covered current source/schema, preservation, stale commands,
  platform permissions and scheduling limitations. Direct X pages returned403.
- No production code, dependencies, APK or existing data changed; 0.1 remains
  the delivered app. 0.2 implementation/tests/device verification not started.
- Await user's optional feature package and execution-method selection.

## 2026-10-22 — 0.2 delivered

- Implemented approved core + Q/N/B: 50-minute focus default, optional10-minute
  breaks, durable task-owned Notebook topic titles/notes, native notification
  countdown/actions, bounded per-task reminders, readable history and board state.
- Five Important independent-review findings fixed; documented callback/intent/
  midnight/key regressions and always-available full daily-note expansion.
- Final71 tests pass; lint0 errors/4 UseKtx style warnings; assembleDebug passes.
- APK: /home/jowker/Downloads/Ember-0.2.0.apk, 11,038,023 bytes; SHA256 ec2e8020ea1b6726e916b4f1e93641134ad4e2898dd0720f2ae1a2800e8ab44c.
- Original signing identity preserved; package/version/ARM64/zip alignment checked;
  original0.1 APK unchanged. Room1→2 migration and backup compatibility tested.
- Physical Infinix checks unrun: adb listed no device. No merge/publication/Git
  initialization. See docs/verification-v02.md for exact limits and install steps.
