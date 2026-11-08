# Ember growth research: focused follow-up

Date: 2026-10-28. Researcher: explicitly requested GPT-6 Astra, medium effort.
Scope: turn the earlier eight proposals into one visibly useful product journey.
This is a focused source review, not a systematic review or device evaluation.

## Findings

| Primary source | What it supports | Ember adaptation (our proposal) |
| --- | --- | --- |
| [Amazing Marvin: Goals & Objectives](https://help.amazingmarvin.com/amazing-marvin/goals-objectives) | Connects tasks/habits/projects with finite or ongoing goals, progress and check-ins. | Optional outcome per existing task; routine habits need no project setup. |
| [Things: Headings](https://culturedcode.com/things/support/articles/2803577/) | Named sections can organize projects into stages or milestones. | A flat, visible sequence with explicit finish conditions. |
| [RemNote: Flashcard Basics](https://help.remnote.com/en/articles/8663109-flashcard-basics) | Questions and reference answers are authored in notes; practice can be scheduled or topic-specific. | Create a prompt from a saved Notebook entry and retain the source link. |
| [Harkin et al., 2016](https://pubmed.ncbi.nlm.nih.gov/26479070/) | Meta-analysis of progress-monitoring interventions reports improved goal attainment on average. | Retain and revisit actual progress evidence; this does not validate Ember's UI. |
| [Butler, 2010](https://andymatuschak.org/files/papers/Butler%20-%202010%20-%20Repeated%20Testing%20Produces%20Superior%20Transfer%20of%20Learning%20Relative%20to%20Repeated.pdf) | Repeated testing improved later retention and inferential transfer in four educational experiments. | Include explanation/application prompts; do not equate recall with programming mastery. |
| [van Eersel et al., 2016](https://www.frontiersin.org/journals/psychology/articles/10.3389/fpsyg.2016.01977/full) | Replication and follow-up investigate retrieval and focused exposure in transfer. | Attempt before revealing a comparison reference; record self-assessment honestly. |

Product documentation establishes available workflows, not effectiveness.
Experimental learning findings concern bounded educational tasks, not every habit.
No source establishes that this combined Ember release improves personal growth.
The parent independently reopened Marvin and RemNote documentation; the research
agent inspected all six sources. No product code/builds were changed for research.

## Recommendation

Outcome → milestone → existing focus → saved evidence → next action, surfaced
through a first-class Progress destination. Optional Recall practice connects
learning notes to that journey. The release must include the connected flow;
milestone CRUD alone would repeat the thin visible change of v0.3.0.

Alternatives: practice-first is stronger for remembering study material but
weaker for general habits; weekly-review-first helps pacing but may feel like
another statistics page. Choose the combined progress journey as the proposed
default, subject to the user's response about the main job Ember should do.

Use “2 of 4 milestones completed,” not a mastery percentage. A self-rated recall
attempt neither proves a practical skill nor automatically completes a milestone.
Keep the first scheduler user-controlled; no claim of optimized spaced repetition.
