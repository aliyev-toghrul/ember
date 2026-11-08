# Ember current status

As of 2026-11-08. This is the authoritative current-status entry. Historical release evidence remains in linked documents.

- Application baseline: native0.4.0/code5, Room4, offline Today→Focus→saved work→Progress/Recall. [Release evidence](verification-v04.md).
- Active work: visual development, then private Git/CI, then an isolated PostgreSQL learning plan. Preserve features and persistence. No feature redesign authorized.
- Visual milestone: installing official Studio/SDK tooling. Debug-only deterministic Compose fixtures added; preview, Interactive Preview, KVM and emulator flow not yet verified.
- Repository/CI milestone: no existing matching GitHub repository found by authenticated `gh repo list aliyev-toghrul --limit100`; Git initialization/push pending inventory review.
- PostgreSQL: gated on visual and repository evidence; no real data migration or app/backend connection.
- Product scope: YouTube Music integration excluded; user starts external playlist. Usage tracking is descriptive activity data, without automatic productivity judgments/coaching. Permission setup must include clear revocation behavior when implemented.
- Evidence staging: `.tooling/workflow-2026-11-08/`. Source baseline archived there before changes.

## End-of-day gate

Record exact build/test/lint commands and results; Studio preview and emulator checks actually performed; affected feature regressions; migration/backup checks if persistence changed; signing/credential exclusions; Git commits/status/CI references; known failures and next steps. Link logs and architecture decisions here instead of creating competing status summaries.
