# Ember personal production implementation plan

> Execute directly in the existing feature/phone-usage worktree. Single primary owns architecture, integration and heavy processes; one bounded reviewer at stable milestones.

**Goal:** Deliver the full personal next version with fancy dark native visuals and verified data/update safety.
**Architecture:** Extend the existing Kotlin/Compose/Room boundaries. Reuse the independently reviewed stateless Focus components and the accepted data contract; native UI consumes read models, not DB queries.
**Tech Stack:** Java17, Kotlin, Compose BOM2025.04.01, Room2.7.1, Android26–35; no unnecessary new dependencies.
**Spec:** ../specs/2026-11-14-production-design.md; data invariants in 2026-11-09-major-update-data.md on design/major-update-data.

## Scope reduction — user confirmed2026-11-15

Remove separate usage export (inventory11). Defer all laptop capture/transfer/sync (inventory12) for later evaluation; preserve ignored prototypes only. Steps1–3 and applicable final phone acceptance remain. Step4 is removed from this release. Keep existing Progress/Recall and core backup, without further expansion. No Play Store publication. Continue directly to final phone integration/verification and delivery.

## Global constraints and review focus

Preserve user data/signing and untracked cache; no destructive fallback/reset/AVD wipe. One Gradle worker or emulator, never both. Reuse prior green evidence for unchanged source only. Native checks remain distinct from Robolectric and CI. Test restore/recreation, deny/revoke/delete, midnight/zone shifts, duplicate/stale imports and interruption with dirty notes. SQL/Python fundamental exercises remain user-owned.

## 1. Native dark visual integration

- [x] RED: FocusAppearancePreferencesTest proves persisted atmosphere and independence from tracking consent; compile fails before new class exists.
- [x] Integrate FocusVisuals.kt and debug fixtures from reviewed feature/focus-visuals, retaining credits/evidence boundaries.
- [x] Add data/FocusAppearancePreferences.kt; ui/focus/FocusAppearance.kt observes animator scale and resumed lifecycle with observer cleanup.
- [x] Update ui/Theme.kt semantic colors, ui/TodayScreen.kt hierarchy/wrap-safe actions, ui/FocusScreen.kt host wiring. Preserve command IDs/generations, note save/dirty guards and callback behavior.
- [x] Add native-graphics Robolectric proof of atmosphere selection, callback, reduced motion changes/resume and note guards; capture Today/Focus normal, 320dp and2x text.
- [x] Run focused appearance/UI/core-independence tests + lint/debug assembly. Inspect actual rendered artifacts, then record source and limitations.

## 2. Durable usage, privacy and background

Follow original plan S2/S3 and current source signatures; inspect actual domain replay/frontier before choosing entities. Add UsageEntities/Dao/Store and additive Room migration; tests first for atomic replay/CAS, consent epochs, deletion/re-enable and populated migrations. Keep strict backup4 and register restore barrier. Implement separate bounded usage export, stop/delete UI and unique best-effort worker; prove no reads/commits after revocation/deletion. Verify retained history across process death. Do not change core backup format.

## 3. Calendar/day insights

Follow original plan S4. Add domain/DayModels.kt, data/DayRepository.kt, ui/CalendarScreen.kt and ui/DayDetailScreen.kt with independent core/usage errors and selected date/device/zone generation checks. Reach from Today and Progress without replacing existing routes. Test date attribution, midnight, no data versus unavailable, stale replies, recreation/back/dirty notes; inspect real native layout.

## 4. Laptop capture and transfer

Inspect installed Hyprland foreground/idle interfaces and existing host tooling before selecting minimal opt-in collector and transfer. Set explicit paired-device identity/authentication, bounded local storage, retry/revision/conflict/tombstone and gap semantics. Test duplicate/out-of-order/conflicting batches and atomic rejection. Prove a real captured laptop interval arrives on Android with source/freshness; preserve offline operation. No perpetual agent daemon or unsolicited cloud dependency.

## 5. Integrated verification and personal delivery

Batch remaining S1 refresh/revoke/core checks with new calendar/Focus lifecycle, keyboard, large-text, reduced-motion and persistence checks on one owned guest. Review stable final diff independently; fix material findings with regressions. Run exact-final-source CI full gates. Build locally signed update, compare certificate with previous delivered APK, test populated in-place update and backup/restore. Bump version only for the real candidate. Produce changelog, APK hash, update/recovery instructions and truthful limitations. Deliver personally; no Play Store publication.

## Progress

2026-11-14: existing S1 HEAD5d494b7 confirmed, previous builder completed/stopped, Focus/HTML tracked trees clean. S1 runtime acceptance still incomplete. User approved dark direction and delegated retention policy. No build or emulator launched at plan creation.

2026-11-14 visual milestone:20 focused tests + existing UiRenderTest pass; lint0errors/13warnings/1info; debug APK built, previous signer matched. Scoped independent source review had no findings; parent inspected actual native-graphics fixtures and fixed large-text clipping. No new emulator/native acceptance, final CI, version bump or delivery. Next: S2 durable usage/replay/atomic migration.

2026-11-15 archive/export checkpoint: Room5 + real durable repository/collector and separate bounded SAF export implemented;68focused tests/13suites, lint0errors/13warnings/1info and debug APK pass. Delivered signer matched. Background/source observation and the remaining full-version stages continue; no schema5 install or release. See docs/workflow/personal-production-archive-export-2026-11-15.md.

2026-11-15 background slice:19focused tests pass for actual WorkManager uniqueness/cancellation and worker-to-Room behavior, generation/delete/access safety and selection independence. Shared collector and resumed-only archive observation are wired; WorkManager2.12.0 verified compatible with the pinned SDK/toolchain before addition. Scope/render/native/full-version acceptance still pending; calendar layout candidate is staged by one child, parent owns data/integration.


2026-11-15 personal delivery: confirmed phone-only scope implemented and installed0.5.0/code6. Actual populated same-signer update preserves user-set records; targeted native flows and full source/main CI pass. User explicitly stopped further exhaustive feature checks; retained limitations and final requirements evidence are in docs/workflow/personal-production-delivery-2026-11-15.json and physical evidence. Separate verification package removed; actual app launched; signed Downloads APK matches installed bytes. No laptop/export expansion or public release.
