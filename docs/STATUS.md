# Ember current status

## Confirmed release scope — 2026-11-15

User selected cutting separate usage export and deferring laptop capture/transfer/sync to later versions. Ship the native phone version with approved dark design, existing habits/focus/notes/reminders/Progress/Recall, calendar/day insights and optional durable phone usage/background collection. Keep strict core backup4; usage stays local and is not backed up by that format. Laptop prototypes are preserved under ignored .tooling/deferred-laptop-2026-11-15/ and are not shipping code. This user decision supersedes earlier full laptop/export scope below. Final signing/update/data/native checks remain required.

Phone-only integration checkpoint: current calendar/day routes and error retries, resumed archive observation, and separate usage-export removal passed5focused tests plus lint/debug APK (0errors/13warnings/1info). Calendar native-graphics navigation/recreation/320dp2x and date/DST fixtures are included. [Exact current proof](workflow/personal-production-phone-scope-2026-11-15.json). Remaining work is final version metadata, exact-source CI, signing/update/data/native verification and personal APK delivery; no laptop/sync work remains in this release.

## Personal production version — single lead active (2026-11-15)

Durable archive/export commit `aa521dc5d619ce97e8a4e8891842faf18724fb66` is pushed and exact [CI43681886186](https://github.com/aliyev-toghrul/ember/actions/runs/43681886186) passed helpers, full unit tests, lint, APK and upload gates. Native navy Today/Focus integration is committed, with persisted atmosphere and reactive reduced motion. Earlier GrowthFlow fixture failure was diagnosed and corrected; [UI/replay evidence](workflow/personal-production-ci-replay-2026-11-15.md).

Current durable archive/export checkpoint adds Room5 sources/windows/intervals, additive4→5 and core restore barrier, actual repository/collector/ViewModel wiring, durable control/tombstone semantics, bounded replay and separate SAF usage export. Focused68tests/13suites, lint and debug APK all pass; lint0errors/13warnings/1info. The APK signer matches delivered0.4.0. [Current archive/export evidence](workflow/personal-production-archive-export-2026-11-15.md). Schema5 has not been installed or deployed; native/in-place update acceptance is pending.

User-approved direction: fancy dark blue/black native surfaces with selected light accents; no show-off3D. [Design](superpowers/specs/2026-11-14-production-design.md) and [execution plan](superpowers/plans/2026-11-14-personal-production.md) remain authoritative. Selected personal-use policies:30 rolling UTC days plus current partial hour, no pre-enable/disabled-period backfill, stop retains history, deletion advances read floor and leaves collection off, usage export separate from strict core backup4.

Background/source observation code is now implemented with19focused tests passing: shared single-flight runtime, unique15min best-effort WorkManager task, generation/epoch input checks, permission/stop/delete cancellation, and lifecycle-scoped Room observations. [Focused evidence](workflow/personal-production-background-2026-11-15.json). APK/native checks for this newer slice will be combined with the calendar integration. Remaining: calendar/day insights, real laptop capture/transfer, integrated Android lifecycle/accessibility/runtime checks and populated signed update verification. Full scope is required; S1 or UI alone is not this release. PostgreSQL learning stays isolated/user-written and music remains deferred. Main, physical phone, existing AVDs and delivered0.4.0 APK remain untouched; no new personal release or Play Store publication. Local candidate signer previously matched delivered0.4.0, but an in-place update is still unverified.

## S1 phone usage — code verified; runtime acceptance pending (2026-11-14)

Companion accepted design `5778174` and authorized S1 on `feature/phone-usage` in the isolated `codex-phone-usage` worktree. Main is unchanged. Optional Android foreground activity now has independent Today/Settings wiring; only collection/source preferences persist, while usage readings remain in memory. Usage Access is explicitly enabled and rechecked on return/resume. Device totals union overlapping intervals; missing coverage remains partial, and an empty query is not proof of zero activity. Ordinary habits, focus, Progress and Recall remain independent of usage access. Music remains deferred.

Verification: the full local suite passed134 tests plus lint/debug assembly before review fixes. All18 affected post-review tests and local debug assembly then passed, including the three reproduced regressions and real core navigation with denied usage access. Companion reviewed/closed those source findings. Code `0899c08` is pushed; [exact-code CI43584561709](https://github.com/aliyev-toghrul/ember/actions/runs/43584561709) passed all full gates; actual owned-emulator acceptance remains pending. The first start refused the RAM guard; after headroom increased, the selected owned emulator booted, passed nonce/lease/transport checks with SELinux enforcing, installed/launched this APK, and displayed/responded to Ember Today/Settings. Usage Access was later observed allowed, with human input attribution unresolved. The user then stopped the emulator and paused the goal. Real usage refresh, revocation and the remaining core guest smoke are pending; S1 is not accepted. [S1 usage/setup/evidence](workflow/phone-usage-verification-2026-11-14.md). No Room migration, background worker, laptop transfer, cloud, Focus visual integration or backup/signing change is part of S1. The infrastructure cold-boot limitation below remains in force.



As of2026-11-14 on `feature/phone-usage`. Historical release/infrastructure evidence below remains valid within its recorded scope.

## Application and scope

Native0.4.0/code5, Room4, offline Today→Focus→saved work→Progress/Recall preserved. S1 adds optional usage and typed core read recovery; session timing, product records, Room schemas and core backup format remain unchanged. [Release evidence](verification-v04.md).

Music integration is deferred; the user currently starts music externally. Usage tracking is descriptive activity data without automatic productivity judgments/coaching. S1 adds explicit Android Usage Access setup/return/revocation behavior. Tracking is optional and core habits remain offline without it.

## Completed infrastructure milestones

- Studio Rabbit2 installed, project imported with Java17; actual Today/Focus Compose Preview rendered; Interactive Preview click/dialog transition verified. Keyboard text entry in Preview remains unverified. [Visual instructions](workflow/visual-development.md).
- Pixel5/default Android35 x86_64 emulator booted with verified KVM; actual app installed/launched; Today/Progress/Recall and real focus start/pause/resume verified using synthetic Demo task. Emulator stopped afterwards; physical phone never targeted.
- Private repository [aliyev-toghrul/ember](https://github.com/aliyev-toghrul/ember), reviewed baseline and small infrastructure commits; reviewed infra/worktree-ownership history fast-forwarded into main through74bebf3; the linked worktree under ../ember-worktrees/infra-review and both checkouts' AVD data are preserved. [Branch/recovery/signing instructions](workflow/version-control.md).
- Actual GitHub CI run [42487488831](https://github.com/aliyev-toghrul/ember/actions/runs/42487488831) passed tests/lint/debug assembly atad6c2d3.3-day debug APK retention confirmed; downloaded CI APK signature verified and differs from the locally installed-update APK certificate. CI does not receive the local signing key. No unverified feature release tag created.

## Linked-worktree repair — 2026-11-08

The linked checkout now passes KVM, actual Android boot, read-only boot-nonce ownership with SELinux enforcing, transport-pinned APK installation and launch, and Today→Progress→Recall interaction. Fourteen focused helper tests pass; the worktree APK assembles offline. [Commands, root causes and screenshots](workflow/worktree-verification-2026-11-08.md).

The prior gray-window attempt failed ownership after Android had already booted: qemu-props could not set the custom vendor property under this image's SELinux policy. The helper now supplies androidboot.ember.owner and checks ro.boot.ember.owner without changing policy. It also handles emulator-rewritten INI whitespace, resolves only emulator-5580's transport from supported devices -l output, uses the guest's supported stdin-install syntax, and preserves command stderr/exit codes. Checkout token, lease, PID birth identity, AVD, transport pinning, in-guest nonce guard and pidfd stop remain required.

A guest System UI timeout dialog appeared during the first app capture; choosing Wait allowed the real UI to render and respond. This is a recorded startup limitation, not proof of smooth cold boots. No host graphics/compositor changes were made. The owned emulator was stopped after verification; lease/token cleanup and empty adb devices output were confirmed. AVD data was retained.

Repair code commit `e028486` passed [CI run42504282493](https://github.com/aliyev-toghrul/ember/actions/runs/42504282493): helper checks, Android unit tests, lint, debug assembly and APK artifact upload. Companion accepted this repair within its documented limitations. Main was fast-forwarded from3085a47 through reviewed HEAD74bebf3, without rewriting history; the linked branch/worktree remains available. After that reviewed HEAD, integration adds documentation and the CI-only metaspace correction below; emulator helpers and production source remain unchanged. [Main CI](https://github.com/aliyev-toghrul/ember/actions/workflows/android.yml?query=branch%3Amain) is checked separately for the pushed integration commit; branch CI alone does not establish the main result.

## Main integration and local launch — 2026-11-08; CI recorded2026-11-09

Fetched origin and confirmed main/origin/main at3085a47 and local/remote reviewed branch at74bebf3, with both worktrees clean and no other active Ember builder/helper. Main was an ancestor, so `git merge --ff-only refs/heads/infra/worktree-ownership` succeeded. On main, all14 helper regressions and shell syntax checks passed. Production source and Room schemas are unchanged. Emulator verification was not repeated; the initial System UI timeout and unverified repeated cold-boot smoothness above remain limitations.

Main integration run [42505441847](https://github.com/aliyev-toghrul/ember/actions/runs/42505441847) at3d63b0f failed before test execution: `./gradlew testDebugUnitTest --no-daemon --max-workers=1` reached `:app:compileDebugUnitTestKotlin` and raised `java.lang.OutOfMemoryError: Metaspace` under the384MiB cap. The CI unit-test command now overrides only metaspace to768MiB; local gradle.properties, heap, one-worker limit, tests and emulator checks are unchanged. Raw failure evidence: ignored `.tooling/main-integration/ci-failed.log`. Corrected main commit `56e2d58` passed [CI run42505902304](https://github.com/aliyev-toghrul/ember/actions/runs/42505902304): helper checks, Android unit tests, lint, debug assembly and artifact upload. Result/log evidence is saved under ignored `.tooling/main-integration/ci-success.json` and `ci-success.log`. The final follow-up commit records this evidence only; documentation-only pushes are excluded from CI by the existing workflow. The infrastructure integration is complete within the documented cold-boot limitation.

Main still has its original legacy AVD and no ignored developer.json for the new helper. Before first use of these helpers in main, run `./scripts/ember-setup --sdk /home/jowker/Projects/ember/.tooling/android-sdk`. This reuses installed tooling and prepares a separately named main-checkout AVD; it does not adopt, overwrite or wipe the legacy AVD or the verified linked-worktree AVD. Setup was not rerun during integration. Then open `./scripts/ember-studio`. For emulator use, finish any Studio indexing/build first, build this checkout, and keep `./scripts/ember-emulator start` in the foreground; wait for the verified-ready message before install/launch from another main-checkout terminal. [Exact workflow](workflow/visual-development.md).

## Verification and limitations

Exact commands, logs, screenshots, local/CI distinctions and failures: [infrastructure evidence](workflow/verification-2026-11-08.md). Local debug fixture compilation passed; CI ran full unit tests/lint/assembly. bash syntax checks pass. No persistence change; existing Room/backup regressions remain in the CI suite.

API35 forces2560MB guest RAM. Use one heavy activity at a time; emulator launcher requires3GiB available RAM. Initial indexing was expensive on this2-core/8GB host. Physical phone/OEM delivery and physical keyboard/TalkBack remain unverified. Isolated Studio profile remains available in .tooling/studio; tooling and all local data/signing material stay untracked.

## PostgreSQL learning / next review

[Isolated PoC proposal](architecture/postgresql-learning-poc.md) compares observed native/container availability, optional FastAPI, schema/migration/transaction/identity/revision/idempotency/conflict/tombstone rules and acceptance experiments. Docker is installed but inactive/unreachable; native PostgreSQL tools are absent. No SQL/Python exercise implementation, database installation, cloud dependency, real-data migration or Android API integration was made.

Companion should review the native/on-demand vs container runtime choice and mutation/conflict contract before an environment-only learning brief. The user writes the learning implementations.

## End-of-day gate

Record exact build/test/lint results; actual Preview/emulator checks; affected feature regressions; Room/backup checks when persistence changes; credential/signing exclusions; Git status/commit/CI references; known failures and next steps. Link evidence here rather than copying status into multiple ledgers.
