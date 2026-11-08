# Ember Growth: proposed next release

Status: implementation authorized by the user on 2026-11-04; connected native flow implemented, release verification in progress.
Current implementation decisions: docs/superpowers/plans/2026-11-04-connected-growth.md.
The Nov4 scope supersedes earlier pending product questions below.
Baseline: shipped v0.3.0/code4, Room3/backup3, 91 passing tests at delivery.
Candidate release: v0.4.0/code5. Version is an engineering choice, not a promise
that the feature is already built.

## Intent and decisions

The user wants meaningful new capabilities and a visible change after the broad
Astra research. Next step alone felt too small. User asked to plan first, then
continue, and explicitly authorized an Astra research sub-agent.

Proposed outcome: open Ember, see what you are working toward, resume a concrete
piece of work, retain evidence of the result, and optionally practice what you
learned. General daily habits continue without needing learning/project setup.

The following are proposals, not preferences already confirmed by the user:
three root destinations Today / Progress / Recall; one active outcome per task;
flat milestones; manual recall scheduling; moving Leaderboard into Progress.
The user accepted the clickable preview on 2026-10-28. The standalone concept
is available at `docs/prototypes/ember-growth-v1.html`; product design feedback
and clarification about the main job/manual input remain pending.

## What visibly changes

| Surface | User action and visible result |
| --- | --- |
| Today | Daily tasks plus a compact Continue section showing the selected task, current milestone and existing next step; a Recall due entry when relevant. |
| Progress | Active outcomes across tasks, completed milestone counts, latest saved evidence, and direct Continue actions. Completed outcomes remain browsable. |
| Task progress | A vertical milestone sequence with finish conditions; the current milestone is highlighted and completed milestones open their evidence. |
| Session finish / Notebook | Attach the saved work to a milestone; optionally turn the note into a Recall prompt. |
| Recall | Due prompts and a task-filtered library; attempt → reveal → self-assess → choose next review. |

Retain Ember's graphite/orange identity and flame. The change is in navigation,
information hierarchy and useful actions. Today remains the default entry point.
Leaderboard remains available as a labeled destination inside Progress. Existing
task creation, check-in, undo, archive, timer and backup remain reachable.

Today uses a vertically scrollable layout: date/settings, active-session strip,
Continue (up to three recent active outcomes), due Recall entry, daily summary
and existing task controls. With no outcomes/prompts, it remains a useful habit
screen and shows a short optional setup entry, not empty placeholder panels.

Progress is useful immediately after upgrade: show recent titled Notebook
entries and completed Next steps from existing records in a Recent work timeline,
with their task names and direct open actions. Label these as recorded activity,
not achieved outcomes or evidence of mastery. Outcome/milestone setup is optional.
Link an existing entry with one selection instead of asking the user to rewrite
it. Ask for a Recall prompt only on an explicit Create recall action; do not
interrupt every completed session with mandatory forms.

## Example journey and release boundary

Task: Practice Python. Outcome: Build a CSV analysis script independently.
Milestones: load and validate CSV; compute grouped summaries; handle bad input.

1. Open Progress, choose the existing task and create the outcome/milestones.
2. Select a current milestone. Continue opens task-linked focus with the current
   milestone and existing next step visible.
3. At the end, save a titled Notebook entry and attach it to the milestone.
4. Explicitly complete the milestone. The map shows the result and its evidence.
5. From the saved note, create “Why does splitting by comma fail for quoted CSV?”
   with a comparison answer. Later attempt before revealing the reference.
6. Reopen Ember: Today offers the current work; Progress retains the result;
   Recall offers prompts whose chosen review date has arrived.

All six steps belong to this release. Do not ship only database support, empty
tabs, milestone CRUD, or another isolated task card as the completed upgrade.

## Progress rules

- An existing task may have no outcome, one active outcome, and retained completed
  or archived outcomes. Outcomes have a title; milestones have a title and a
  concrete finish condition. No nested milestones/dependencies.
- Each outcome has an ordered flat list. Users explicitly choose at most one
  unfinished current milestone. Completing/archiving it clears that selection;
  the UI offers selection of another rather than silently picking one.
- Show completed/total non-archived milestones. With zero milestones show “Add
  your first milestone,” not 0% progress. No skill-strength/mastery percentage.
- Completion is explicit and reversible. A milestone may be completed without
  evidence, labeled “No evidence attached”; evidence is useful, not compulsory.
- Completing an outcome requires at least one non-archived milestone and all of
  them complete, followed by explicit confirmation. Reopening restores it as
  active only if the task has no other active outcome; otherwise explain the
  conflict and let the user explicitly archive/complete the current outcome.
- Evidence can be a link to a saved focus Notebook entry or a short standalone
  result note with an optional HTTP(S) artifact URL. No file/photo uploads.
- Linking a Notebook entry does not copy/edit its text; later note edits remain
  visible. Evidence cards indicate their source. The source must belong to the
  same task. Removing a link preserves the Notebook entry.
- Focus launched from a milestone retains that milestone context across pause,
  navigation and restart. Finishing focus offers attaching its saved entry;
  starting from ordinary task detail still works without a milestone.
- Existing Next step remains task-scoped. Changing the selected milestone shows
  the existing step and offers editing; it does not silently replace its text.
- Archived tasks/outcomes remain readable and are excluded from Continue.
  Archived tasks cannot mutate progress or start practice; unarchiving preserves
  their records. Completed outcomes retain readable evidence and can be reopened.
- All growth actions remain separate from daily completion, streak credit,
  focus timer expiry and reminder delivery.

## Recall rules

- Create a prompt from a saved focus entry with a nonblank title/note. Store the
  task/source ID, user-authored question and independent reference answer.
  Editing the source note does not silently change the reference answer.
- Source notes stay reachable. Optionally associate a prompt with a milestone of
  the same task. Linking a prompt never completes that milestone.
- Before Reveal, require either a typed answer or an explicit “I tried mentally”
  action. Mental attempts store no invented answer text.
- After Reveal, choose “Recalled”, “Needed help” or “Not yet”, labeled as
  self-assessment. Save one attempt containing question/reference snapshots,
  optional written answer, assessment and review timestamp. Repeated taps must
  not create duplicates.
- Choose next review: Tomorrow / In 3 days / In 7 days / Pick date / No schedule.
  These are manual choices, not a scientifically optimized interval algorithm.
  New prompts use an explicitly chosen date or remain unscheduled.
- Due means scheduled local date <= today. Show due count and allow practice at
  any time from the library. Opening/closing/skipping without saving does not
  record an assessment or reschedule a prompt. No backlog penalty or new streak.
- At most five prompts are offered per quick-review batch; ending early is
  allowed and leaves unreviewed dates intact. The library remains fully usable.
- Edit/archive a prompt with history retained. Unsaved answer/reveal state is
  scoped to prompt/revision; source changes/import cannot silently overwrite
  newer records. Saving an attempt and its chosen next date is atomic.

## Engineering boundaries

Reuse Kotlin/Compose/Room, task IDs, Notebook sessions, Next step, timer commands,
mutation mutex/transactions, explicit success/failure callbacks and backup UI.
No new service/backend/network permission is required.

Add domain records for outcomes, milestones, evidence links/result notes,
session-to-milestone context, Recall prompts and Recall attempts. Keep these
outside existing completion/session credit calculations. New Room tables and
indices provide FK integrity, one-active-outcome/current-milestone uniqueness,
and a unique attempt operation ID for duplicate protection.

Plan an additive schema3→4 migration and backup4 including the new collections.
Retain migrations/schemas1–3 and accept backups1–4. Missing v4 collections,
duplicate IDs, orphan/cross-task links, invalid dates/states and oversize text
must fail validation before replacement. Preserve existing imported timer and
reminder normalization. Older APKs cannot open the new schema/backup format.

Suggested limits: outcome/milestone title120, finish condition1000, evidence
text2000, URL2048, question500, reference/attempt answer4000 characters. User text
is plain text. Require a nonblank question/reference; allow a blank written
answer only for the explicit mental-attempt mode. Engineering may adjust these
limits before implementation if existing backup bounds require it, documenting
the exact resulting limits in the implementation plan.

Use focused domain/data/UI files rather than placing all new behavior in
MainActivity or EmberStore. Extend the current route/state ownership deliberately;
Back, notification entry, active timer navigation and restoration must be tested.
No unrelated navigation-library migration or theme rewrite.

## Acceptance and visual proof

1. A user can perform the complete six-step Python journey and find both the
   milestone evidence and Recall history after restart and export/restore.
2. A Walk outside task needs none of the new setup and retains normal check-in,
   undo, streak and reminder behavior. No growth action awards daily credit.
3. Existing v0.3 records survive upgrade; old backups import; invalid new imports
   leave the current database intact; duplicate saves and stale edits are safe.
4. Source links enforce same-task ownership; archived records remain readable;
   completing/reopening milestones/outcomes cannot create conflicting current
   records or silently discard evidence.
5. A due Recall batch permits typed and mental attempts, hides the reference
   until the attempt, retains self-assessments and obeys explicit local dates.
6. New Today/Progress/Recall screens and the complete journey are demonstrated,
   not only isolated components. Verify small phone, landscape, 2× text, keyboard
   visibility, meaningful empty states and accessible action labels.

The user-approved clickable preview has been prepared and browser-checked.
Review the proposed flow before Android implementation; accepting the preview
did not approve the full product scope. Build/test/device evidence is separate.

## Deferred deliberately

Weekly scheduling/review, recovery mode, widgets, AI question generation/grading,
social features, XP/badges, automatic milestone inference, skill scores, nested
projects, attachments, cloud sync and new notifications. These are potential
later work, not hidden acceptance requirements for this release.

## Evidence and open feedback

See `docs/research/2026-10-28-growth-research.md`. Source-backed components are
goals/milestones, note-linked practice and progress monitoring; this precise
combination is our product proposal. Benefit for this user remains to be tried.

Pending user feedback: whether visible outcomes or learning retention should
dominate, and how much manual authoring is acceptable. The combined
journey is the proposed default; no response is represented as agreement.

Independent builder check: no material contradiction in the design. Two product
questions remain consequential: which real task should the release make easier,
and how much manual milestone/question authoring the user is willing to do.
The immediate Recent work timeline addresses the empty-upgrade problem; it does
not resolve the user's willingness to maintain learning content. Confirm this
before treating the proposed combined scope as an implementation requirement.
