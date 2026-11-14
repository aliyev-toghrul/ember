# Personal production visual slice — 2026-11-14

Baseline: feature/phone-usage5d494b7; previous separate builder confirmed stopped. One primary owns source and heavy processes. User approved dark navy/black fancy design and delegated practical data policies for the personal next version. No main integration, final version bump, install/update, emulator boot or release occurred in this slice.

## Change and evidence boundary

Shared navy semantic palette, Today daily completion header and adaptive task actions; reviewed stateless Focus components copied from feature/focus-visuals33bfc20 (debug fixture lineage0763015), now hosted by the actual Focus screen. Local atmosphere preference defaults Night, persists explicit choice, and remains separate from sessions/consent. Host observes animator scale and resumed lifecycle; ambient work stops when disabled/backgrounded. Existing generation-bearing commands, remainingMillis, note drafts and guarded back/save/discard logic are preserved. No Room/schema, backup codec, usage collection, signing configuration or dependency change.

A short-lived read-only reviewer found no regressions in Theme/Today/Focus host, appearance preference/motion observer and Focus visuals. The parent inspected generated fixtures and corrected narrow2x-text symbol/title clipping and task-header wrapping. This is source review plus Robolectric native graphics, not emulator, TalkBack or native keyboard proof.

## Actual local checks

1. Test-first command for FocusAppearancePreferencesTest failed as expected with unresolved FocusAppearancePreferences before its implementation existed.
2. `./gradlew testDebugUnitTest --tests dev.toghrul.ember.FocusIntegrationTest --tests dev.toghrul.ember.data.FocusAppearancePreferencesTest --tests dev.toghrul.ember.UsageIndependenceTest --tests dev.toghrul.ember.domain.SessionRulesTest --tests dev.toghrul.ember.data.SessionStoreTest --offline --no-daemon --max-workers=1` passed20tests,0failures/errors, in5m31s including compilation. Integration scenario exercises dirty note surviving Day/Night, one Resume command with the original generation, unchanged remaining time, dirty-back dialog, preference independence, live motion setting/resume changes, and real393dp/320dp2x-text layouts.
3. `./gradlew testDebugUnitTest --tests dev.toghrul.ember.UiRenderTest lintDebug assembleDebug --offline --no-daemon --max-workers=1` passed in3m42s. Existing real-app navigation/render regression passed (one JUnit case containing the pre-existing navigation scenarios). Lint:0errors,13warnings,1information. Non-blocking warnings include imported Compose modifier/offset conventions and SharedPreferences KTX suggestions; none was suppressed. Debug APK assembled.
4. `apksigner verify --print-certs` succeeded for the local APK and previously delivered Downloads/Ember-0.4.0.apk. Both certificate SHA256 digests are05b7ed4e8ae0b02b6d0821253464671de3ba77af3c445d362fad1aae89f7d738. Signature equality is not an in-place update/data-preservation test. This is still the development debug APK/code5, not a new release candidate.
5. Source-color calculations: body/surface15.65:1, muted/raised7.26:1, orange/background7.49:1, gold/surface12.26:1. These are unblended token calculations, not rendered contrast/performance measurements.

Machine-readable check summaries: [focused tests](personal-production-visuals-2026-11-14/focused-20.json), [render/lint/APK](personal-production-visuals-2026-11-14/render-lint-apk.json), [source contrast](personal-production-visuals-2026-11-14/source-contrast.json). Only product-focused synthetic fixtures are included: [Today](personal-production-visuals-2026-11-14/today.png), [Focus night](personal-production-visuals-2026-11-14/focus-night.png), [320dp2x Today](personal-production-visuals-2026-11-14/today-large-text.png).

## Diagnosed test failures

An initial fixture mistakenly used Int rather than the real String session generation; corrected without production API changes. Continuous animation under Robolectric accumulated ShadowTrace sections and exhausted the384MiB test heap; static render fixtures now set animator scale0, while motion changes are tested separately. Deterministic render took13.5s with no heap error. A motion scenario passed in isolation but multiple Compose test methods in one class reused the lazily cached AndroidUiDispatcher.Main/Choreographer across Robolectric sandbox resets; combining the integration scenarios into the repository's existing single-sandbox pattern preserved every assertion and passed. No heap/worker increase, disabled assertion or production animation removal was used. One Gradle warning reported metaspace pressure under the existing384MiB cap; the successful builds retained that cap.

## Remaining release work

Durable usage/atomic additive migration, calendar/day insights, optional background collection, real Hyprland capture/transfer with provenance/retry/conflicts, integrated Android refresh/revoke/core/lifecycle/back/keyboard/large-text/reduced-motion acceptance, final full CI, whole-version review and signed populated update verification. Physical phone/OEM behavior and Play Store publication are not established. Personal-use deliverable remains the full version; S1 or this visual milestone alone is not release acceptance. Music stays deferred; isolated PostgreSQL learning remains user-written.
