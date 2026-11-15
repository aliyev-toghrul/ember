# Ember current status

## Personal production version — single lead active (2026-11-14)

Latest checkpoint2026-11-15: UI7f07f5b exact CI43616870609 failed1/140 in an old GrowthFlow render fixture after animated Focus integration. Diagnosis and targeted static-fixture correction preserved all assertions. Replay-frontier/episode metadata preparation is also implemented (no DB migration). After fixes, all144local tests/33suites, lint and debug assembly pass. New exact CI still pending; [current evidence](workflow/personal-production-ci-replay-2026-11-15.md).


The user approved a fancy dark blue/black native direction with selected light accents, and delegated practical data policies for this personal release. The sun/moon reference is a small optional detail; show-off3D is excluded. [Reconciled design](superpowers/specs/2026-11-14-production-design.md) and [execution plan](superpowers/plans/2026-11-14-personal-production.md) cover the full next version; S1 alone is not the release. The previous separate builder is stopped; one primary owns source and heavy tools in this existing worktree.

Active uncommitted slice: navy semantic theme, Today hierarchy/adaptive task cards, reviewed Focus visual components integrated into the actual Focus screen, local atmosphere preference and reactive reduced-motion/lifecycle policy. Session commands, timer calculations, note guards, Room4, backup4 and signing configuration are preserved. The first visual slice passed20 focused tests plus the existing real-app navigation/render test, lint with0errors (13warnings/1informational finding) and debug assembly. The local APK signer matches the previously delivered0.4.0 signer; no in-place update was attempted. [Visual slice evidence](workflow/personal-production-visuals-2026-11-14.md). No emulator restart, main merge, personal APK delivery or Play Store publication has occurred.

Selected data policies:30 rolling UTC days plus current partial hour, no pre-enable/disabled-period backfill, stop retains history, deletion advances read floor and leaves collection off; usage export stays separate from strict core backup4. Durable history/calendar, background collection, laptop capture/transfer and integrated native acceptance remain to be built and verified. PostgreSQL learning stays isolated and user-written; music is deferred.

UI verification note: Robolectric's continuous-animation trace accumulation exhausted the test heap on the first render run. Static render fixtures now disable animations; their native-graphics rendering completed in13.5seconds with no heap error. Reduced-motion behavior is tested separately. An isolated motion/lifecycle test passed; multiple Compose methods sharing one Robolectric class encountered cached-dispatcher/sandbox lifecycle issues, so the new integration scenarios now follow the existing one-scenario-per-sandbox pattern. The combined focused run subsequently passed, as did the existing navigation/render regression and lint/APK run. Full-version CI and integrated native acceptance are still pending. Native keyboard/TalkBack/runtime acceptance remains separate.

## S1 phone usage — code verified; runtime acceptance pending (2026-11-14)

Companion accepted design `5778174` and authorized S1 on `feature/phone-usage` in the isolated `codex-phone-usage` worktree. Main is unchanged. Optional Android foreground activity now has independent Today/Settings wiring; only collection/source preferences persist, while usage readings remain in memory. Usage Access is explicitly enabled and rechecked on return/resume. Device totals union overlapping intervals; missing coverage remains partial, and an empty query is not proof of zero activity. Ordinary habits, focus, Progress and Recall remain independent of usage access. Music remains deferred.

Verification: the full local suite passed134 tests plus lint/debug assembly before review fixes. All18 affected post-review tests and local debug assembly then passed, including the three reproduced regressions and real core navigation with denied usage access. Companion reviewed/closed those source findings. Code `0899c08` is pushed; [exact-code CI43584561709](https://github.com/aliyev-toghrul/ember/actions/runs/43584561709) passed all full gates; actual owned-emulator acceptance remains pending. The first start refused the RAM guard; after headroom increased, the selected owned emulator booted, passed nonce/lease/transport checks with SELinux enforcing, installed/launched this APK, and displayed/responded to Ember Today/Settings. Usage Access was later observed allowed, with human input attribution unresolved. The user then stopped the emulator and paused the goal. Real usage refresh, revocation and the remaining core guest smoke are pending; S1 is not accepted. [S1 usage/setup/evidence](workflow/phone-usage-verification-2026-11-14.md). No Room migration, background worker, laptop transfer, cloud, Focus visual integration or backup/signing change is part of S1. The infrastructure cold-boot limitation below remains in force.



The user subsequently requested resuming and finalizing the full next version, including the desired design. This documentation reconciliation does not accept S1 or redefine that version as an S1-only release. The visual gap remains unresolved: whether the existing HTML direction is sufficient and missing in Android, or itself needs refinement. Further implementation awaits the next precise assignment.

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
