# Ember current status

## 1.1.0-rc4 preview — built and verified locally 2026-12-06 (branch `v1.1/main`)

Package `dev.toghrul.ember.next`, versionCode 12, Room v7 (no migration), backup v5 unchanged. `dist/Ember-1.1.0-rc4-preview.apk`
(SHA-256 `35c5fbcee55daa64517c7248497a044b5b8b34fa12044cf0eb8a7ae65295eb97`), debug-signed with SHA-1
`CF:7D:F0:5F:28:D6:10:C5:3D:FF:B6:09:10:61:9C:4A:29:6E:74:3F`, the key registered with the Google OAuth Android client.

- Root cause of "Google Tasks does not connect" in earlier hand-offs: an `app-debug.apk` (`dev.toghrul.ember`) was delivered
  instead of the preview build; Google rejects that package (code 10). Only ship `assemblePreview`.
- Scope: Google Tasks two-way for completion only (allowlisted Manage/University/Projects; auto-sync on open, every ~2 min
  while open, WorkManager ~15 min; offline outbox), per-column "+" for local tasks, practice pool by "Topic:" prefix,
  "Remove from Ember" for Google tasks (local archive, Google untouched), flexible reading. See
  [release notes](RELEASE_NOTES.md) and [Google Tasks integration](integration/google-tasks.md).
- Verified: `./gradlew testDebugUnitTest lintDebug assemblePreview` — 272 tests, 0 failures (1 opt-in screenshot test
  skipped), lint 0 errors. `TodayColumnsRenderTest` re-enabled: its hang was leftover resumed activities in the test, proven
  by a bounded probe (the screen settles with one composition); the test now fails instead of hanging if Today never settles.
- Not verified: live Google Tasks against the real account on a phone (needs the user's device and consent), background
  worker timing on the OEM phone.


## Confirmed release scope — 2026-11-15

User selected cutting separate usage export and deferring laptop capture/transfer/sync to later versions. Ship the native phone version with approved dark design, existing habits/focus/notes/reminders/Progress/Recall, calendar/day insights and optional durable phone usage/background collection. Keep strict core backup4; usage stays local and is not backed up by that format. Laptop prototypes are preserved under ignored .tooling/deferred-laptop-2026-11-15/ and are not shipping code. This user decision supersedes earlier full laptop/export scope below. Final signing/update/data/native checks remain required.

## 0.5.0 personal release — installed and delivered2026-11-15

Version0.5.0/code6, Room5, strict core backup4. The locally signed personal APK is installed on the authorized Android14 phone and delivered at `/home/jowker/Downloads/Ember-0.5.0.apk`. Actual installed and delivered bytes match SHA256 `e973afa11d41fcc36f04467a41776ea2bb92759f583b5788362672794479993a`; its certificate matches the actual previous0.4.0 APK. Private pre-update data/APK backups remain retained. Populated4→5 migration preserves all user-set records; existing launch reconciliation only advanced one expired reminder deadline.

Reviewed source5a730b4 passed full [branch CI43700907176](https://github.com/aliyev-toghrul/ember/actions/runs/43700907176). Main was clean at ac74a5f and fast-forwarded/pushed to1ff1bf0; full [main CI43703035780](https://github.com/aliyev-toghrul/ember/actions/runs/43703035780) also passed helpers/unit tests/lint/APK/upload. Later delivery records change documentation only. The pre-existing cache and AVD/signing files remain preserved.

Native checks include task/create/complete/calendar/day, Focus pause/resume/atmosphere/notebook/dirty-back and process restart, usage grant/revoke/regrant/stop/delete persistence,2x font and Tab focus, strict core4 SAF export/restore and invalid-file rejection. Test mutations used a separate fresh Ember Verify app; that package was removed, phone font/animator settings restored, and the actual personal Ember launched. User explicitly stopped further exhaustive feature checks. Screen-off/return Focus completion passed; continuous locked-background notification delivery, TalkBack audio and overnight OEM periodic timing are not claimed. No public/store release was made.

[Release notes and recovery](releases/0.5.0.md), [delivery/requirements record](workflow/personal-production-delivery-2026-11-15.json), [physical evidence/limits](workflow/personal-production-physical-2026-11-15.json), [design](superpowers/specs/2026-11-14-production-design.md), [plan](superpowers/plans/2026-11-14-personal-production.md).

## Historical stage evidence

The following entries describe earlier stages; the confirmed scope and current candidate above supersede their old pending-work lists.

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
