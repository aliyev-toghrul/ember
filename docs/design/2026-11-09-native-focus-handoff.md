# Native Focus Visual Components — Integration Handoff

**Date:** 2026-11-09  
**Assignment:** AGY Assignment 2 — Native Focus Visual Components  
**Branch:** `feature/focus-visuals`  
**Base:** `ac74a5f` (Ember `main`)  
**Direction:** Direction A surfaces + selected Direction B tactile/depth controls  

---

## 1. Executive Summary & Direction Alignment

Per the user's decision and Companion's review, Ember adopts:
- **Direction A Surfaces:** Matte graphite foundation (`#101113`, `#1B1D20`), crisp 1px borders (`#383B41`), calm day/night ambient lighting, without requiring backdrop blur or custom shaders; rendering cost has not been profiled.
- **Direction B Tactile Depth:** Physical 2.dp button press translation, debossed selector track with elevated sliding thumb, and tactile Canvas-drawn iconography.

This handoff delivers three public, stateless Jetpack Compose components awaiting native validation and integration in `dev.toghrul.ember.ui.focus`:
1. `FocusBackdrop`: Ambient day (warm amber) or night (indigo + deterministic stars) background with optional breathing glow.
2. `FocusAtmosphereToggle`: Tactile Sun / Moon selector pill with radio-group selection semantics and a single callback path; native hit bounds and interaction behavior remain to be verified.
3. `FocusActionButton`: High-contrast, tactile Pause / Resume primary action button with restrained physical keycap depth.

All three components are strictly decoupled from session, timer, database, and settings logic. They support **Android 26+ (API 26)** without requiring `RenderEffect`, hardware shaders, or third-party libraries.

---

## 2. Public Component Specifications

### 2.1 `FocusBackdrop`

```kotlin
package dev.toghrul.ember.ui.focus

@Composable
fun FocusBackdrop(
    isNight: Boolean,
    motionEnabled: Boolean = true,
    modifier: Modifier = Modifier,
)
```

- **Visual Behavior:**
  - **Day:** Ambient radial gradient centered at top (`Offset(w * 0.5f, -h * 0.08f)`) with `EmberColors.Orange` (16% alpha) and `EmberColors.Gold` (6% alpha) fading into `EmberColors.Background` (`#101113`).
  - **Night:** Ambient radial gradient with soft indigo (`#8A94D2`, 14% alpha) and deep slate (`#3C446E`, 6% alpha), supplemented by 14 subtle deterministic star coordinates across the upper canvas.
  - **Motion:** When `motionEnabled = true`, day/night crossfades smoothly over 400ms (`tween`) and a subtle breathing alpha multiplier oscillates between 0.92f and 1.08f over a 4200ms cycle. When `motionEnabled = false`, transitions are instantaneous (`snap()`) and breathing is disabled (fixed 1.0f).
- **Drawing implementation:** Uses `androidx.compose.foundation.Canvas` without backdrop blur. Gradients, lists and paths are constructed during drawing; allocation cost and frame performance have not been measured.

### 2.2 `FocusAtmosphereToggle`

```kotlin
package dev.toghrul.ember.ui.focus

@Composable
fun FocusAtmosphereToggle(
    isNight: Boolean,
    onNightChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    motionEnabled: Boolean = true,
    modifier: Modifier = Modifier,
)
```

- **Visual Behavior:**
  - Debossed track in `EmberColors.Surface` (`#1B1D20`) with 1px border (`#383B41`) and pill radius (`24.dp`).
  - Elevated sliding thumb in `EmberColors.Raised` (`#24262A`) with subtle top border highlight that slides horizontally to indicate the active state.
  - Custom Canvas-rendered **Sun** (8 radial rays + central disc) and **Moon** (sharp bezier crescent).
- **Interaction & State Contract:**
  - Strict idempotent gesture handling: Tapping the already selected segment is a no-op. Invokes `onNightChange` exactly once per state transition.
  - Layout after the November14 correction: each selectable segment has a 48dp minimum and content-driven height; the outer track adds 4dp padding. The indicator follows measured content height. Effective hit bounds and enlarged-text rendering still require runtime inspection.
  - Semantics: Container is a `selectableGroup()`, each segment declares `Role.RadioButton` with explicit selected/unselected state.
  - Disabled state: `alpha = 0.38f`, non-clickable.

### 2.3 `FocusActionButton`

```kotlin
package dev.toghrul.ember.ui.focus

@Composable
fun FocusActionButton(
    paused: Boolean,
    onToggle: () -> Unit,
    enabled: Boolean = true,
    motionEnabled: Boolean = true,
    modifier: Modifier = Modifier,
)
```

- **Visual Behavior:**
  - **Running Session (`paused = false`):** Button displays "Pause session" with double-bar pause icon on `EmberColors.Raised` (`#24262A`) with 1px border (`#383B41`). Contrast must be evaluated using the actual text and button surface colors, including disabled states; no measured ratio is provided here.
  - **Paused Session (`paused = true`):** Button displays "Resume session" with right-pointing play triangle in `EmberColors.Background` (`#101113`) on vibrant `EmberColors.Orange` (`#FF7A38`). Intended as the higher-priority action; contrast has not been independently measured.
  - **Tactile Keycap Depth:** Outer container provides a 2.dp bottom lip foundation (`#15171A` for dark, `#C7541A` for orange). When pressed, the button surface translates Y by `2.dp` (`animateDpAsState`), physically depressing the keycap and covering the lip. When unpressed, it returns cleanly.
  - When `motionEnabled = false`, the press translation is 0.dp (static).
- **Semantics:** Declares `Role.Button` and informative content description ("Resume session" / "Pause session").

---

## 3. Integration Guide for `FocusScreen.kt`

The following snippet demonstrates how `FocusScreen.kt` can integrate these components cleanly without altering domain models or introducing race conditions.

```kotlin
// In dev.toghrul.ember.ui.FocusScreen.kt:

import dev.toghrul.ember.ui.focus.FocusBackdrop
import dev.toghrul.ember.ui.focus.FocusAtmosphereToggle
import dev.toghrul.ember.ui.focus.FocusActionButton

@Composable
fun FocusScreen(
    session: SessionRecord,
    task: TaskRecord,
    now: ClockReading,
    isNightAtmosphere: Boolean,               // Provided by host (SharedPreferences)
    onNightAtmosphereChange: (Boolean) -> Unit, // Provided by host
    motionEnabled: Boolean = true,            // Resolved from Settings.Global.ANIMATOR_DURATION_SCALE
    // ... remaining existing parameters
) {
    // ... existing note state & save guards

    Box(Modifier.fillMaxSize()) {
        // 1. Layer atmosphere backdrop behind screen content
        FocusBackdrop(
            isNight = isNightAtmosphere,
            motionEnabled = motionEnabled,
        )

        Column(
            Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            ScreenHeader(
                if (session.kind == SessionKind.BREAK) "Take a breath" else "Your focus",
                back = { if (!saving) guard(back) }
            )

            // 2. Insert atmosphere toggle below header
            if (session.kind == SessionKind.FOCUS && session.activeSlot != null) {
                FocusAtmosphereToggle(
                    isNight = isNightAtmosphere,
                    onNightChange = onNightAtmosphereChange,
                    enabled = !saving,
                    motionEnabled = motionEnabled,
                    modifier = Modifier
                        .fillMaxWidth(0.68f)
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 8.dp, bottom = 12.dp)
                )
            }

            // ... task name, session guidance, flame, and timer readout

            // 3. Drop-in replacement for primary action button (replaces old lines 84-86)
            if (session.activeSlot != null) {
                FocusActionButton(
                    paused = session.status == SessionStatus.PAUSED,
                    onToggle = {
                        command(
                            if (session.status == SessionStatus.PAUSED)
                                SessionCommand.Resume(session.id, session.generation)
                            else
                                SessionCommand.Pause(session.id, session.generation)
                        ) {}
                    },
                    enabled = !saving,
                    motionEnabled = motionEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                )

                TextButton(
                    onClick = { guard { confirmCancel = true } },
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cancel session")
                }
            }

            // ... notebook and remaining review/break buttons
        }
    }
}
```

### 3.1 Reduced Motion Detection in Host

The host owns the motion policy. Refresh or observe the animator-duration setting when it changes and when the screen resumes, then pass the current value to the stateless components. A value of zero means disabled animations. A one-time `remember(context)` read is insufficient: returning from Settings can keep an obsolete value while the same composition remains alive. Native verification must cover changing the setting while Ember is backgrounded and returning to Focus. No lifecycle/settings wiring is implemented by this component delivery.

### 3.2 Atmosphere Preference Storage

In alignment with CODEX's data specification:
- Atmosphere preference is strictly an **app-level appearance preference**.
- Integration is expected to persist it in private `SharedPreferences` (values: `FOLLOW_DEVICE` [default], `DAY`, `NIGHT`).
- **No Room schema changes** are required or permitted for atmosphere preference.

---

## 4. Provided Debug Previews

All previews are implemented in `app/src/debug/java/dev/toghrul/ember/ui/focus/FocusVisualPreviews.kt`:

1. `FocusVisualsDayRunningPreview`: Full screen in Day atmosphere with running session (393x852).
2. `FocusVisualsNightPausedPreview`: Full screen in Night atmosphere with paused session (393x852).
3. `FocusVisualsDisabledPreview`: Fixture for `enabled = false` (393x852).
4. `FocusVisualsReducedMotionPreview`: Fixture for `motionEnabled = false` (393x852).
5. `FocusVisualsNarrowWidthPreview`: Compact viewport fixture (320x640); native overflow and hit bounds remain unverified.
6. `FocusVisualsLargeTextPreview`: Font scale `1.5x` accessibility fixture (393x852).
7. `FocusAtmosphereToggleDayPreview`: Standalone toggle in Day state (240x80).
8. `FocusAtmosphereToggleNightPreview`: Standalone toggle in Night state (240x80).
9. `FocusActionButtonRunningPreview`: Standalone button in Running / Pause state (360x100).
10. `FocusActionButtonPausedPreview`: Standalone button in Paused / Resume state (360x100).

---

## 5. Evidence and pending acceptance — reviewed 2026-11-14

Source review confirms stateless Boolean/callback interfaces, existing theme-token reuse, Canvas drawing and no additional library or RenderEffect dependency. This supports the intended API26 implementation, but is not an Android26 runtime test.

Code commit `fede54add6e3d3d5f17bfad4a07f2cd6fbeaabba` passed [CI42553643561](https://github.com/aliyev-toghrul/ember/actions/runs/42553643561): unit tests, lint and debug assembly. No new build was run for this documentation correction. Declared previews are fixtures; no native render, TalkBack, keyboard interaction, physical-device contrast or performance proof is supplied.

Source-review findings and current implementation status:

- The action button now observes focus on its existing interaction source and draws a static 2dp content-colored focus border, independent of motion. Native keyboard navigation/contrast remain unverified.
- The selector now measures its row from content, keeps a 48dp minimum per segment and sizes its indicator independently to match that row. New Day/Night fixtures cover 320dp and 2x text; rendered layout/hit behavior remains unverified.
- Resolve motion policy reactively in the host, including return from Settings. Preserve the existing timer, session generation, note drafts and navigation semantics.

Native acceptance must verify day/night appearance, selected/disabled semantics, single callbacks, keyboard focus, large text, actual hit bounds, and reduced-motion updates. Performance and contrast claims require measured evidence before being added. No change to FocusScreen or appearance persistence has been integrated yet.

AGY is unavailable under the November14 workflow. Companion owns this documentation review; CODEX owns S1 usage coding and heavy verification. Focus code corrections/integration will be assigned to CODEX after the S1 review; no second writer or simultaneous local heavy operation is needed.

The November14 Focus source correction is a small Companion-owned parallel task while CODEX implements S1. Its exact source commit/CI is reported in the coordination artifact after verification. No local Gradle/emulator operation is run concurrently with S1. These components remain unintegrated into FocusScreen.

### November14 source verification

Correction commit `33bfc2035e34b59d424cfd1c7751f4c0f48b07dd` passed [CI43581888797](https://github.com/aliyev-toghrul/ember/actions/runs/43581888797): unit tests, Android lint, debug assembly and artifact upload. This proves the branch gates, including compilation of debug fixtures; it does not prove the new focus indicator or enlarged-text layouts on a running device. Native interaction checks above remain pending.

Calculated from the opaque enabled sRGB tokens in Theme.kt, relative-luminance ratios are13.21:1 for Pause text on Raised,7.28:1 for Resume text on Orange, and7.02:1 for Muted text on Surface. These source-color calculations replace the earlier unsupported ratios; disabled/composited colors and device rendering were not measured.
