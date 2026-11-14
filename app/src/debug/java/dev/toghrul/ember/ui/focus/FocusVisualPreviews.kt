package dev.toghrul.ember.ui.focus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.toghrul.ember.ui.EmberColors
import dev.toghrul.ember.ui.EmberTheme
import dev.toghrul.ember.ui.Flame

/**
 * Deterministic debug previews for Focus visual components.
 *
 * Covers day/night, running/paused, disabled, reduced motion, narrow width,
 * and large text scale without external dependencies or data mutation.
 */

@Composable
private fun FocusPreviewMockContainer(
    isNight: Boolean,
    paused: Boolean,
    enabled: Boolean = true,
    motionEnabled: Boolean = true,
) {
    EmberTheme {
        Surface(color = EmberColors.Background) {
            Box(Modifier.fillMaxSize()) {
                // Background atmosphere
                FocusBackdrop(
                    isNight = isNight,
                    motionEnabled = motionEnabled,
                )

                // Foreground content container
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Top: Atmosphere toggle
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "One task. Room to think.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmberColors.Muted,
                        )
                        Spacer(Modifier.height(16.dp))
                        FocusAtmosphereToggle(
                            isNight = isNight,
                            onNightChange = {},
                            enabled = enabled,
                            motionEnabled = motionEnabled,
                            modifier = Modifier.fillMaxWidth(0.72f),
                        )
                    }

                    // Center: Flame & Timer readout
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Flame(
                            modifier = Modifier.size(56.dp),
                            bright = !paused,
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "24:52",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 64.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isNight) Color(0xFFB8B1EC) else EmberColors.Orange,
                        )
                        Text(
                            text = if (paused) "Paused" else "Focusing",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmberColors.Muted,
                        )
                    }

                    // Bottom: Tactile Action Button
                    FocusActionButton(
                        paused = paused,
                        onToggle = {},
                        enabled = enabled,
                        motionEnabled = motionEnabled,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Preview Variations
// -----------------------------------------------------------------------------

@Preview(name = "1. Focus · Day Atmosphere · Running", widthDp = 393, heightDp = 852)
@Composable
fun FocusVisualsDayRunningPreview() {
    FocusPreviewMockContainer(
        isNight = false,
        paused = false,
    )
}

@Preview(name = "2. Focus · Night Atmosphere · Paused", widthDp = 393, heightDp = 852)
@Composable
fun FocusVisualsNightPausedPreview() {
    FocusPreviewMockContainer(
        isNight = true,
        paused = true,
    )
}

@Preview(name = "3. Focus · Controls Disabled", widthDp = 393, heightDp = 852)
@Composable
fun FocusVisualsDisabledPreview() {
    FocusPreviewMockContainer(
        isNight = false,
        paused = false,
        enabled = false,
    )
}

@Preview(name = "4. Focus · Reduced Motion Mode", widthDp = 393, heightDp = 852)
@Composable
fun FocusVisualsReducedMotionPreview() {
    FocusPreviewMockContainer(
        isNight = false,
        paused = false,
        motionEnabled = false,
    )
}

@Preview(name = "5. Focus · Narrow Width Viewport", widthDp = 320, heightDp = 640)
@Composable
fun FocusVisualsNarrowWidthPreview() {
    FocusPreviewMockContainer(
        isNight = false,
        paused = false,
    )
}

@Preview(name = "6. Focus · Large Text Scale (1.5x)", widthDp = 393, heightDp = 852, fontScale = 1.5f)
@Composable
fun FocusVisualsLargeTextPreview() {
    FocusPreviewMockContainer(
        isNight = true,
        paused = true,
    )
}

@Preview(name = "7. Component · Atmosphere Toggle (Day)", widthDp = 240, heightDp = 80)
@Composable
fun FocusAtmosphereToggleDayPreview() {
    EmberTheme {
        Surface(color = EmberColors.Background) {
            Box(Modifier.padding(16.dp)) {
                FocusAtmosphereToggle(
                    isNight = false,
                    onNightChange = {},
                )
            }
        }
    }
}

@Preview(name = "8. Component · Atmosphere Toggle (Night)", widthDp = 240, heightDp = 80)
@Composable
fun FocusAtmosphereToggleNightPreview() {
    EmberTheme {
        Surface(color = EmberColors.Background) {
            Box(Modifier.padding(16.dp)) {
                FocusAtmosphereToggle(
                    isNight = true,
                    onNightChange = {},
                )
            }
        }
    }
}

@Preview(name = "9. Component · Action Button (Running / Pause)", widthDp = 360, heightDp = 100)
@Composable
fun FocusActionButtonRunningPreview() {
    EmberTheme {
        Surface(color = EmberColors.Background) {
            Box(Modifier.padding(16.dp)) {
                FocusActionButton(
                    paused = false,
                    onToggle = {},
                )
            }
        }
    }
}

@Preview(name = "10. Component · Action Button (Paused / Resume)", widthDp = 360, heightDp = 100)
@Composable
fun FocusActionButtonPausedPreview() {
    EmberTheme {
        Surface(color = EmberColors.Background) {
            Box(Modifier.padding(16.dp)) {
                FocusActionButton(
                    paused = true,
                    onToggle = {},
                )
            }
        }
    }
}


@Preview(name = "11. Toggle · Narrow Day · 2x text", widthDp = 320, heightDp = 180, fontScale = 2f)
@Composable
fun FocusAtmosphereToggleLargeDayPreview() {
    EmberTheme {
        Box(Modifier.padding(24.dp)) {
            FocusAtmosphereToggle(false, {}, motionEnabled = false, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Preview(name = "12. Toggle · Narrow Night · 2x text", widthDp = 320, heightDp = 180, fontScale = 2f)
@Composable
fun FocusAtmosphereToggleLargeNightPreview() {
    EmberTheme {
        Box(Modifier.padding(24.dp)) {
            FocusAtmosphereToggle(true, {}, motionEnabled = false, modifier = Modifier.fillMaxWidth())
        }
    }
}
