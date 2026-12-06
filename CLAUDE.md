# CLAUDE.md — Ember V1.1 Agent Quick Reference

> **Canonical Policy:** Read `AGENTS.md` and `harness/PROJECT_STATE.md` at session start. Keep all work scoped to `/home/jowker/Projects/ember-v1.1` (branch `v1.1/main`).

## Core Invariants
1. **Originals Untouched:** Never modify `/home/jowker/Projects/ember`, `/home/jowker/Projects/ember-worktrees/*`, or `.tooling/personal-production/*`. Read original SQLite DBs strictly with `?immutable=1` URI mode.
2. **Legacy & Sibling Boundaries:** Leave root `progress.md` (`v0.1`–`v0.2` archive) and sibling `e2e/` (opaque-box E2E track) untouched during `:app` sprints.
3. **Zero Secrets / Raw Personal Data:** Never commit raw personal task/session text, OAuth tokens, or client secrets. `Backup.kt` must exclude OAuth credentials.
4. **Scientific Integrity:** `NULL != 0` everywhere; migrated `v4`/`v5` sessions stay excluded from V1.1 covariate denominators; `n < 5` suppresses inferential/CI output; zero synthetic productivity scores or causal claims.
5. **UI & Anti-Slop:** Follow `docs/UI_DESIGN_REFERENCES.md` and `docs/architecture/v1.1-architecture.md` (Light+Dark parity, `tnum`, `Not recorded / Skip`, `rememberFocusMotionEnabled()`, TalkBack/keyboard a11y). Never run `npx skills add`.

## Key Documentation & Harness Paths
- Harness state: `harness/{PROJECT_STATE,SPRINT_PLAN,DECISIONS,KNOWN_ISSUES,RUN_LOG,ACCEPTANCE_CRITERIA}.md`
- Requirements & specs: `docs/specs/v1.1-requirements.md`
- Architecture & migration: `docs/architecture/{historical-archaeology,v1.1-architecture}.md`, `docs/migration/migration-plan.md`
- Research & SAP: `docs/research/{research-foundations,research-questions,experiment-protocol,statistical-analysis-plan,privacy-and-limitations,supervisor-approval}.md`

## Standard Verification Commands (8GB Host)
```bash
# Android unit/Robolectric tests, lint, and the phone APK (preview build; see AGENTS.md §7)
./gradlew testDebugUnitTest lintDebug assemblePreview --offline --no-daemon --max-workers=1

# Python helper tests
python3 -B -m unittest discover -s scripts/tests -v

# Opaque-box E2E verification (separate track)
bash e2e/run_e2e.sh
```
*Sandbox note:* If `~/.gradle` is read-only (`0755`), run with `GRADLE_RO_DEP_CACHE=/home/jowker/.gradle/caches` and a writable `GRADLE_USER_HOME` (mirroring `e2e/run_e2e.sh`).
