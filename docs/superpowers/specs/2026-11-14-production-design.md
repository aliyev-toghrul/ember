# Ember personal production version — reconciled design

Date: 2026-11-14. Lead: this single Codex conversation; previous builder remains stopped.

## Final personal-release scope — user confirmed 2026-11-15

User explicitly selected removing inventory11 (separate usage export) and12 (laptop capture/transfer/sync), with12 to be reconsidered in later versions. The shipping candidate is the phone app: approved dark native design, existing habits/tasks/focus/notes/reminders/Progress/Recall, durable calendar/day insights, and optional durable Android usage with background collection. Existing strict core backup/restore remains. No new feature work beyond that scope; finish integration, signing/update/data safety and native verification. Separate usage export is removed from UI/API/code; usage history stays local and outside core backup4.

Laptop prototype sources are preserved only in ignored .tooling/deferred-laptop-2026-11-15/, outside shipping code. No laptop importer, schema6, sync backend or permanent service is part of this release. Music, SQL learning and Play Store publication remain deferred. Earlier full-scope sections below are historical and superseded by this confirmed scope.

## User direction and scope

User approves proceeding with a fancy native design using dark blue, black and other dark colors, with selected light accents. Original sun/moon example is optional detail, not the product centerpiece. References 5 and 9 supply layered surfaces, typography and coordinated movement; no show-off 3D. Existing HTML is inspiration, not acceptance evidence. The user delegates practical policy decisions for this personal version; Play Store publication is later.

The full next version includes native visual polish, optional Android usage, durable calendar/day insights, Hyprland foreground/idle laptop collection and real transfer with retry/provenance/conflicts. Preserve offline habits, notes, timing/generations, back/unsaved drafts, Progress/Recall, core backups and signing/update compatibility. Music stays deferred. PostgreSQL learning stays isolated and user-written; it is not a cloud prerequisite for a personal Android release.

## Visual contract

Shared semantic palette: background #080D18, surface #101B2E, raised #1B2A42, border #35465F, text #F1F4FA, muted #ACB9CD; existing warm orange/gold identity plus blue accents. Native system sans for prose; monospace for timer/data where useful. Today has a spacious navy header, daily completion summary and practical task cards. Existing task actions and their labels stay discoverable. Wrap actions on narrow/large-text screens. Focus reuses reviewed Canvas backdrop, atmosphere selector and tactile pause/resume component; parent retains session commands, note guards and routing. Night is initial atmosphere (lead's reversible choice for this dark-first brief); explicit day/night choice persists locally. Atmosphere never changes timer/usage consent.

Motion answers interaction. Ambient breathing is disabled when animations are disabled or Focus is not resumed. Observe animator-scale changes and refresh on resume. No 3D engine, remote fonts, WebView, new image service or runtime blur dependency. Native layouts need 320dp/2x-text, keyboard/TalkBack and reduced-motion validation. Prototype or rendered fixtures are not native device acceptance.

## Data policies selected within user delegation

Use the existing observed foreground/resumed estimate and explicit coverage/freshness. Retain 30 rolling UTC days plus current partial hour. No pre-enable/disabled-period backfill. Stop retains history; deletion advances read floor and leaves collection off. Separate bounded usage export; strict core Snapshot4 and old imports unchanged. Additive migrations only. Use source/generation/revision barriers for restore, revocation and deletion. Background collection is optional, unique and best-effort at 15 minutes. No combined phone+laptop duration or automatic productivity judgment.

Calendar is reached from Today usage and Progress, preserving the three existing root tabs. Dates and sources switch without accepting stale results. Preserve completion literal dates; attribute legacy sessions to their start date with cumulative elapsed, not invented hourly allocations. Laptop collection is opt-in; default to local authenticated pairing/transfer or explicit files after inspecting installed host capabilities. Transport must be reconciled concretely before implementation; no speculative daemon, cloud, account or public port. Core personal data is never replaced by synthetic fixtures.

## Verification boundary confirmed2026-11-15

The user explicitly said: "skip the not needed parts. I do not need you to fully check all features." Finish with critical signed update/data preservation, targeted native checks and current full CI evidence; do not expand into exhaustive feature coverage. Report remaining physical/OEM/accessibility limits honestly. This instruction supersedes the earlier exhaustive native checklist below.

## Release acceptance

All feature slices and native acceptance are required; S1 green CI is not release acceptance. Focused changed-behavior tests, populated migration/backup compatibility, final exact-source CI, deliberate owned-emulator verification, signer comparison against previous delivered APK, in-place update evidence and product-focused screenshots. Verify export/restore failure behavior and retained records. Preserve pre-existing cache/AVD/signing files. Physical-device limitations remain explicit; never claim error-free software or store readiness from CI alone. Personal delivery is authorized; public/store publication requires a separate request.
