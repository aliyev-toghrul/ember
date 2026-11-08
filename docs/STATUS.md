# Ember current status

As of2026-11-08. This is the authoritative current-status entry; historical release/plan documents are evidence, not competing current state.

## Application and scope

Native0.4.0/code5, Room4, offline Today→Focus→saved work→Progress/Recall preserved. No production source/schema changes in this infrastructure task. [Release evidence](verification-v04.md).

YouTube Music integration excluded; user starts external playlists manually. Usage tracking is descriptive activity data without automatic productivity judgments/coaching. Future permissions must have explicit setup/revocation behavior; no new tracking feature or permission was added here.

## Completed infrastructure milestones

- Studio Rabbit2 installed, project imported with Java17; actual Today/Focus Compose Preview rendered; Interactive Preview click/dialog transition verified. Keyboard text entry in Preview remains unverified. [Visual instructions](workflow/visual-development.md).
- Pixel5/default Android35 x86_64 emulator booted with verified KVM; actual app installed/launched; Today/Progress/Recall and real focus start/pause/resume verified using synthetic Demo task. Emulator stopped afterwards; physical phone never targeted.
- Private repository [aliyev-toghrul/ember](https://github.com/aliyev-toghrul/ember), reviewed baseline and small infrastructure commits; clean isolated infra/visual-review worktree under ../ember-worktrees/infra-review. [Branch/recovery/signing instructions](workflow/version-control.md).
- Actual GitHub CI run [42487488831](https://github.com/aliyev-toghrul/ember/actions/runs/42487488831) passed tests/lint/debug assembly atad6c2d3.3-day debug APK retention confirmed; downloaded CI APK signature verified and differs from the locally installed-update APK certificate. CI does not receive the local signing key. No unverified feature release tag created.

## Verification and limitations

Exact commands, logs, screenshots, local/CI distinctions and failures: [infrastructure evidence](workflow/verification-2026-11-08.md). Local debug fixture compilation passed; CI ran full unit tests/lint/assembly. bash syntax checks pass. No persistence change; existing Room/backup regressions remain in the CI suite.

API35 forces2560MB guest RAM. Use one heavy activity at a time; emulator launcher requires3GiB available RAM. Initial indexing was expensive on this2-core/8GB host. Physical phone/OEM delivery and physical keyboard/TalkBack remain unverified. Isolated Studio profile remains available in .tooling/studio; tooling and all local data/signing material stay untracked.

## PostgreSQL learning / next review

[Isolated PoC proposal](architecture/postgresql-learning-poc.md) compares observed native/container availability, optional FastAPI, schema/migration/transaction/identity/revision/idempotency/conflict/tombstone rules and acceptance experiments. Docker is installed but inactive/unreachable; native PostgreSQL tools are absent. No SQL/Python exercise implementation, database installation, cloud dependency, real-data migration or Android API integration was made.

Companion should review the native/on-demand vs container runtime choice and mutation/conflict contract before an environment-only learning brief. The user writes the learning implementations.

## End-of-day gate

Record exact build/test/lint results; actual Preview/emulator checks; affected feature regressions; Room/backup checks when persistence changes; credential/signing exclusions; Git status/commit/CI references; known failures and next steps. Link evidence here rather than copying status into multiple ledgers.
