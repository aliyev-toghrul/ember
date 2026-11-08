# Ember Growth delivery roadmap

Status: superseded for execution by 2026-11-04-connected-growth.md following explicit user authorization. Historical roadmap retained; do not infer current source or delivered APK version from this document.

**Goal:** Ship the complete outcome → work → evidence → practice → resume journey.
**Spec:** `docs/superpowers/specs/2026-10-28-growth-design.md`.
**Research:** `docs/research/2026-10-28-growth-research.md`.
**Stack:** existing Kotlin, Compose, Room; offline; no new service.

## Release composition

| Work package | Visible deliverable | Files/seams | Proof before moving on |
| --- | --- | --- | --- |
| 1. Product flow and preview | Today / Progress / Recall with realistic populated and empty states | Design documents; optional preview outside app/ | User can identify where to resume work, see an outcome and practice a note |
| 2. Progress and persistence | Outcomes, flat milestones, explicit current selection, retained result evidence | New domain/GrowthModels.kt, domain/GrowthRules.kt, data/GrowthStore.kt; Database.kt, Backup.kt, EmberViewModel.kt | Task isolation, one-current constraints, completion/reopen, archive, stale/double saves, Room3→4 and backup1–4 preservation |
| 3. Connected progress UI | Progress overview, task milestone map, evidence detail, Continue into focus | New ui/ProgressScreen.kt, ui/TaskProgressScreen.kt, ui/MilestoneEditor.kt; MainActivity.kt, FocusScreen.kt, TaskHistory.kt | Real outcome→milestone→focus→note→evidence→complete→reopen journey |
| 4. Recall persistence and practice | Note-linked prompts, typed/mental attempt, reveal, self-assessment, next date, attempt history | New domain/RecallModels.kt, domain/RecallRules.kt, data/RecallStore.kt, ui/RecallScreen.kt, ui/RecallEditor.kt, ui/RecallPracticeScreen.kt; shared schema/backup/state | Atomic save/reschedule, immutable attempt snapshots, duplicate operation ID, local-date queue, archived/source ownership, restore |
| 5. Today and navigation integration | Three usable root destinations; current work and due practice visible from Today | Dashboard.kt (or extracted TodayScreen.kt), MainActivity.kt, Leaderboard.kt; new domain/GrowthOverview.kt if projections merit it | New user, existing user without growth setup, populated user, Back/notification/timer navigation, screen restoration |
| 6. Review, migration and release proof | Complete APK with visible end-to-end demonstration | Focused JVM/Room/native tests, screenshots, README, verification-v04.md, app version | Full suite, lint, build, signer/alignment/manifest, upgrade and backup evidence; device limits explicit |

Packages 2–5 are implementation milestones, not independent “finished upgrade”
APKs. The delivered release includes the connected visible workflow.

Progress must populate Recent work from existing Notebook/Next step records
before any new setup. Creating outcomes/prompts is optional; existing-note linking
does not require re-entry. Include this existing-user state in package5's proof.

## Data ownership decisions to pin in the implementation checklist

- GrowthStore and RecallStore share the existing database, mutation mutex and
  transaction boundary; they must not create independent locks or side stores.
- Outcome/task and milestone/outcome relations are mandatory. Evidence and Recall
  source relations validate same-task ownership both at mutation and import.
- Session-to-milestone context survives timer transitions and remains separate
  from completion credit. Bind it atomically with a successful start; a conflict
  must not attach a different existing timer to the requested milestone.
- The existing current Next step remains task-scoped; no duplicate milestone
  next-step field is introduced.
- Recall attempt and reschedule are one operation; expected prompt revision and
  operation ID protect stale and repeated submissions. Attempts retain the
  question/reference used at that time.
- New observers must not mark the combined screen fully loaded before required
  collections arrive. Reset or validate restored editor state on import.
- One additive database version and backup version cover this complete release.
  Final record definitions/signatures and exact test assertions are written into
  the executable implementation plans after the product design review.

## Review focus

1. Archived/deleted-or-restored owners: no orphan evidence, cross-task sources or
   editable stale screens; preserved history remains accessible.
2. Active timer conflicts: Continue cannot silently switch, relabel or complete
   another session. Routine focus remains usable without growth context.
3. Clock/timezone changes: Recall due dates use local calendar semantics; past
   attempt timestamps and existing daily completion dates are not rewritten.
4. Fast repeated taps / rotation / process recreation: no duplicate attempt,
   milestone completion or lost saved work; an unsaved draft is not silently
   treated as a completed action.
5. Empty/large/long-text data: no misleading zero mastery, broken scrolling,
   hidden primary actions or giant mandatory setup flow.

## Acceptance gates

- [x] Prepare the user-requested clickable preview: `docs/prototypes/ember-growth-v1.html`; browser flow checks passed.
- [ ] Review the concrete product design and incorporate user feedback.
- [ ] Produce focused implementation plans for progress and Recall using the
  approved shared data interfaces and release boundary.
- [ ] Preserve a source/schema/APK baseline; this repository is currently non-Git.
- [ ] Add focused failing regressions before each meaningful behavior change.
- [ ] Complete and demonstrate the whole Python journey plus an ordinary habit.
- [ ] Independently review final code and resolve material findings.
- [ ] Run `./gradlew testDebugUnitTest --offline --no-daemon --max-workers=1`.
- [ ] Run `./gradlew lintDebug --offline --no-daemon --max-workers=1` separately.
- [ ] Run `./gradlew assembleDebug --offline --no-daemon --max-workers=1` separately.
- [ ] Verify same-signer update, APK alignment/manifest/hash and backup migration;
  record actual phone checks separately from native test renders.
- [ ] Update README, release evidence and shared context; deliver only after the
  complete visible release boundary is satisfied.

Execution recommendation: main agent implements the tightly connected data/UI
changes in sequence; a fresh agent reviews persistence and final integration.
No concurrent Gradle builds or edits while Gradle is reading source inputs.
This recommendation does not require the user to manage agent scheduling.

## Independent design review

A fresh Astra reviewer found no material implementation contradiction and agreed
the complete-journey boundary avoids another isolated feature release. It flagged
two product assumptions: the user's primary real task and willingness to author
milestones/questions. These require user feedback, not engineering guesses.
The design now explicitly provides a useful Progress view from existing records
and keeps new capture optional. No product code/builds were changed.
