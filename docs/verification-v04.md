# Ember 0.4 connected growth verification

Delivered 2026-11-05: version0.4.0/code5, package dev.toghrul.ember.

Fresh commands, each --offline --no-daemon --max-workers=1: testDebugUnitTest **102 tests, 0 failures/errors/skips**; lintDebug **0 errors, 5 UseKtx warnings, 1 informational state-allocation suggestion**; assembleDebug **BUILD SUCCESSFUL**. Final XML results retained in workdir/final-results/. Full tests completed in4m3s, lint2m2s, build2m3s.

APK: ~/Downloads/Ember-0.4.0.apk (also dist/ember-debug.apk). Signature verified and matches delivered0.3.0; zipalign -c -P16 4 passed; manifest confirms code5/name0.4.0 and no INTERNET permission.

SHA256: `c750e6c6c514c7601e113d6d8be82b28453d5698816d7913ef913f2f8dfd5288`. Size 11300167 bytes. Signer SHA256: `05b7ed4e8ae0b02b6d0821253464671de3ba77af3c445d362fad1aae89f7d738`.

Implemented native flow: Today shows current Next step and previous blocker; optional roadmap/current milestone supplies a finish condition; actual focus timer can be stopped early; work capture saves session-owned Notebook text, blocker, independent contribution, descriptive support label, optional HTTP(S) artifact URL and same-task existing Notebook link, plus task Next step in one transaction. Progress retains work and explicit milestone decisions. Recall stores a user question/reference, requires written or explicit mental attempt, and atomically saves self-assessment and manual review date. No timer/work/Recall/milestone operation gives daily completion credit.

Existing records are used for Recent work without setup. No demo data is inserted in production. Ordinary habits do not require roadmaps/reflections. There is no deadline import, mastery score, backend, account, agent/API dependency or network permission.

Storage: additive Room3→4, schemas1–3 retained; backup4 explicitly includes all growth collections and accepts1–4. Validation precedes replacement and enforces ownership, references, lengths, dates and active constraints. Imported timers become interrupted history; reminders remain disabled. Old APKs cannot read schema4/backup4; retain pre-update backup. Maximum backup8MB.

Tests: GrowthFlowTest performs actual Compose semantics/navigation and real store/timer commands: roadmap→prepare→start→pause→early stop→capture→link existing note→explicit milestone complete/reopen→question→attempt/reveal→self-assess/schedule→recreate→resume→backup/restore. Screenshot fixtures are test-only. GrowthStoreTest/GrowthBackupTest/MigrationTest exercise no-credit rules, early stop elapsed time, active timer conflict, cross-task/stale writes, timer-independent reflection saves, immutable attempts/idempotency, invalid restore atomicity, literal old backups and file-backed1/2/3→4 upgrade/reopen.

Workdir: `.tooling/growth-2026-11-04/`; source archive `source-before.tar.gz`; independent review `review.md`. Initial envelope test failed before implementation. Native test harness required real draw after layout and matching unmerged field labels. Independent review found stale preparation, Focus-vs-Work drafts, discard restoration, timer-generation draft loss, source return navigation and archived reference visibility; corrections are in source.

Physical device installation, OEM screen-off delivery, reboot, physical keyboard/IME, TalkBack and process death remain unverified. Robolectric activity recreation is not proof of physical process-death behavior. No phone/user data was replaced. Current learning benefit remains for the user to evaluate.

## Review and verification limits

The reviewer rechecked corrections; one remaining source-Recall return identity edge was fixed and added to the passing native flow. No further material persistence findings were reported. Physical Android behavior remains unrun. 393dp portrait native renders were inspected; alternate-size captures in the fixture are cropped/reframed and do not establish responsive landscape/small-device behavior. New screens at2× text, physical IME and TalkBack remain unverified.

Full-suite attempts initially received SIGTERM from earlyoom (signal trace identified PID518; journal recorded native test memory growth). Reusing one test drawing bitmap and isolating test classes via forkEvery=1 reduced retained native memory without removing tests. The existing unknown-backup test was updated from4 to5 because4 is now supported. Full suite then passed. No desktop service or memory policy was changed. Resource guard audit only; no broad cleanup.
