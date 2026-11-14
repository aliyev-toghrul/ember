package dev.toghrul.ember.ui.focus

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.toghrul.ember.ui.EmberColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Deterministic star coordinate for night atmosphere backdrop.
 */
private data class BackdropStar(
    val xNorm: Float,
    val yNorm: Float,
    val radiusDp: Float,
    val baseAlpha: Float,
)

private val deterministicStars = listOf(
    BackdropStar(0.12f, 0.08f, 1.2f, 0.45f),
    BackdropStar(0.28f, 0.05f, 1.5f, 0.65f),
    BackdropStar(0.42f, 0.12f, 1.0f, 0.35f),
    BackdropStar(0.68f, 0.07f, 1.4f, 0.55f),
    BackdropStar(0.85f, 0.14f, 1.1f, 0.40f),
    BackdropStar(0.20f, 0.19f, 0.9f, 0.30f),
    BackdropStar(0.55f, 0.18f, 1.3f, 0.50f),
    BackdropStar(0.78f, 0.22f, 1.5f, 0.60f),
    BackdropStar(0.92f, 0.28f, 1.0f, 0.35f),
    BackdropStar(0.08f, 0.32f, 1.2f, 0.45f),
    BackdropStar(0.35f, 0.29f, 0.8f, 0.30f),
    BackdropStar(0.62f, 0.34f, 1.1f, 0.40f),
    BackdropStar(0.48f, 0.40f, 1.4f, 0.50f),
    BackdropStar(0.82f, 0.44f, 1.2f, 0.45f),
)

/**
 * Stateless ambient atmosphere backdrop for Focus mode.
 *
 * Renders warm daytime radial glow (amber/orange) or nighttime indigo glow with subtle
 * deterministic stars against Ember's dark background (#101113).
 *
 * Compatible with Android 26+ without shaders, blur, or hardware layer requirements.
 * When [motionEnabled] is false, animations and breathing cycles remain completely static.
 */
@Composable
fun FocusBackdrop(
    isNight: Boolean,
    motionEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val nightTransition by animateFloatAsState(
        targetValue = if (isNight) 1f else 0f,
        animationSpec = if (motionEnabled) tween(durationMillis = 400) else snap(),
        label = "nightTransition",
    )

    val breathingMultiplier: Float = if (motionEnabled) {
        val infiniteTransition = rememberInfiniteTransition(label = "backdropBreathing")
        val breath by infiniteTransition.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "breathAlpha",
        )
        breath
    } else {
        1.0f
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val glowCenter = Offset(w * 0.5f, -h * 0.08f)
        val glowRadius = max(w, h) * 0.85f

        // Solid foundation
        drawRect(color = EmberColors.Background)

        // Day warm radial glow
        val dayAlpha = (1f - nightTransition) * breathingMultiplier
        if (dayAlpha > 0.001f) {
            val dayBrush = Brush.radialGradient(
                colors = listOf(
                    EmberColors.Orange.copy(alpha = 0.16f * dayAlpha),
                    EmberColors.Gold.copy(alpha = 0.06f * dayAlpha),
                    Color.Transparent,
                ),
                center = glowCenter,
                radius = glowRadius,
            )
            drawRect(brush = dayBrush)
        }

        // Night indigo radial glow
        val nightAlpha = nightTransition * breathingMultiplier
        if (nightAlpha > 0.001f) {
            val nightBrush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF8A94D2).copy(alpha = 0.14f * nightAlpha),
                    Color(0xFF3C446E).copy(alpha = 0.06f * nightAlpha),
                    Color.Transparent,
                ),
                center = glowCenter,
                radius = glowRadius,
            )
            drawRect(brush = nightBrush)

            // Subtle deterministic night stars
            deterministicStars.forEach { star ->
                val starPos = Offset(w * star.xNorm, h * star.yNorm)
                val starRadius = star.radiusDp.dp.toPx()
                val starAlpha = (star.baseAlpha * nightAlpha).coerceIn(0f, 1f)
                drawCircle(
                    color = Color(0xFFE6E8F5).copy(alpha = starAlpha),
                    radius = starRadius,
                    center = starPos,
                )
            }
        }
    }
}

/**
 * Tactile Sun / Moon atmosphere selector pill.
 *
 * Implements Direction A surfaces with Direction B debossed track and elevated tactile thumb.
 * Adheres to accessibility requirements: >= 48dp touch target, explicit selection semantics,
 * and guaranteed single callback invocation per gesture.
 */
@Composable
fun FocusAtmosphereToggle(
    isNight: Boolean,
    onNightChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    motionEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .heightIn(min = 56.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .background(EmberColors.Surface, RoundedCornerShape(24.dp))
            .border(1.dp, EmberColors.Border, RoundedCornerShape(24.dp))
            .padding(4.dp),
    ) {
        val totalWidth = if (maxWidth == Dp.Infinity || maxWidth <= 0.dp) 220.dp else maxWidth
        val segmentWidth = totalWidth / 2

        val indicatorOffset by animateDpAsState(
            targetValue = if (isNight) segmentWidth else 0.dp,
            animationSpec = if (motionEnabled) tween(durationMillis = 200) else snap(),
            label = "indicatorOffset",
        )

        // Match the content-driven row without making the thumb determine its height.
        Box(Modifier.matchParentSize()) {
            Box(
                modifier = Modifier
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .offset(x = indicatorOffset)
                    .background(EmberColors.Raised, RoundedCornerShape(20.dp))
                    .border(
                        width = 1.dp,
                        color = if (isNight) Color(0xFF484D63) else Color(0xFF4A4438),
                        shape = RoundedCornerShape(20.dp),
                    ),
            )
        }

        // Segment touch targets and labels
        Row(
            modifier = Modifier
                .width(totalWidth)
                .height(IntrinsicSize.Min)
                .selectableGroup(),
        ) {
            // Day segment
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 48.dp)
                    .selectable(
                        selected = !isNight,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = {
                            if (enabled && isNight) {
                                onNightChange(false)
                            }
                        },
                    )
                    .semantics {
                        contentDescription = if (!isNight) "Day atmosphere, selected" else "Day atmosphere"
                    }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    SunIcon(
                        active = !isNight,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Day",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (!isNight) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (!isNight) EmberColors.Text else EmberColors.Muted,
                    )
                }
            }

            // Night segment
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 48.dp)
                    .selectable(
                        selected = isNight,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = {
                            if (enabled && !isNight) {
                                onNightChange(true)
                            }
                        },
                    )
                    .semantics {
                        contentDescription = if (isNight) "Night atmosphere, selected" else "Night atmosphere"
                    }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    MoonIcon(
                        active = isNight,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Night",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isNight) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isNight) EmberColors.Text else EmberColors.Muted,
                    )
                }
            }
        }
    }
}

/**
 * Restrained tactile Pause / Resume button.
 *
 * Implements physical button depth:
 * - Depresses 2dp on press when motion is enabled, collapsing tactile bottom lip.
 * - Running state (Pause): Calm, readable raised surface with double-bar icon.
 * - Paused state (Resume): High-visibility Ember Orange surface with dark play icon.
 * - Entirely stateless; emits [onToggle] without mutating session or timer models.
 */
@Composable
fun FocusActionButton(
    paused: Boolean,
    onToggle: () -> Unit,
    enabled: Boolean = true,
    motionEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()

    val pressOffsetY by animateDpAsState(
        targetValue = if (isPressed && enabled && motionEnabled) 2.dp else 0.dp,
        animationSpec = if (motionEnabled) tween(durationMillis = 60) else snap(),
        label = "btnPressOffsetY",
    )

    val surfaceColor = if (paused) EmberColors.Orange else EmberColors.Raised
    val contentColor = if (paused) EmberColors.Background else EmberColors.Text
    val borderColor = if (paused) Color(0xFFFF945C) else EmberColors.Border
    val lipColor = if (paused) Color(0xFFC7541A) else Color(0xFF15171A)

    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .wrapContentHeight()
            .padding(bottom = 2.dp)
            .alpha(if (enabled) 1f else 0.38f),
    ) {
        // Tactile bottom lip / foundation
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 2.dp)
                .background(lipColor, RoundedCornerShape(16.dp)),
        )

        // Top button face
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .offset(y = pressOffsetY)
                .background(surfaceColor, RoundedCornerShape(16.dp))
                .border(
                    if (enabled && isFocused) 2.dp else 1.dp,
                    if (enabled && isFocused) contentColor else borderColor,
                    RoundedCornerShape(16.dp),
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = onToggle,
                )
                .semantics {
                    role = Role.Button
                    contentDescription = if (paused) "Resume session" else "Pause session"
                }
                .padding(horizontal = 20.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (paused) {
                    PlayTriangleIcon(
                        color = contentColor,
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    PauseBarsIcon(
                        color = contentColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (paused) "Resume session" else "Pause session",
                    color = contentColor,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Canvas Vector Icons (Self-contained, Zero external dependency, Android 26+)
// -----------------------------------------------------------------------------

@Composable
private fun SunIcon(
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val color = if (active) EmberColors.Orange else EmberColors.Muted.copy(alpha = 0.65f)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val center = Offset(w * 0.5f, h * 0.5f)
        val coreRadius = w * 0.22f

        // Central sun disc
        drawCircle(color = color, radius = coreRadius, center = center)

        // 8 radial rays
        val rayInner = w * 0.34f
        val rayOuter = w * 0.46f
        val strokeWidth = 1.4.dp.toPx()

        for (i in 0 until 8) {
            val angle = (i * PI / 4).toFloat()
            val cosA = cos(angle)
            val sinA = sin(angle)
            val pStart = center + Offset(cosA * rayInner, sinA * rayInner)
            val pEnd = center + Offset(cosA * rayOuter, sinA * rayOuter)
            drawLine(
                color = color,
                start = pStart,
                end = pEnd,
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun MoonIcon(
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val color = if (active) Color(0xFFB8B1EC) else EmberColors.Muted.copy(alpha = 0.65f)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val moonPath = Path().apply {
            moveTo(w * 0.58f, h * 0.08f)
            cubicTo(w * 0.90f, h * 0.18f, w * 0.95f, h * 0.65f, w * 0.70f, h * 0.88f)
            cubicTo(w * 0.45f, h * 1.02f, w * 0.15f, h * 0.88f, w * 0.08f, h * 0.65f)
            cubicTo(w * 0.35f, h * 0.75f, w * 0.68f, h * 0.60f, w * 0.68f, h * 0.28f)
            cubicTo(w * 0.68f, h * 0.18f, w * 0.64f, h * 0.12f, w * 0.58f, h * 0.08f)
            close()
        }
        drawPath(path = moonPath, color = color)
    }
}

@Composable
private fun PlayTriangleIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val triangle = Path().apply {
            moveTo(w * 0.22f, h * 0.12f)
            lineTo(w * 0.86f, h * 0.50f)
            lineTo(w * 0.22f, h * 0.88f)
            close()
        }
        drawPath(path = triangle, color = color)
    }
}

@Composable
private fun PauseBarsIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val barWidth = w * 0.24f
        val barHeight = h * 0.80f
        val cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())

        // Left vertical bar
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.18f, h * 0.10f),
            size = Size(barWidth, barHeight),
            cornerRadius = cornerRadius,
        )
        // Right vertical bar
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.58f, h * 0.10f),
            size = Size(barWidth, barHeight),
            cornerRadius = cornerRadius,
        )
    }
}
