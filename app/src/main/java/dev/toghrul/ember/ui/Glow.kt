package dev.toghrul.ember.ui

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.random.Random

private val CardShape = RoundedCornerShape(24.dp)

/** Fine monochrome grain, built once and tiled. Gives the glows the printed, matte look instead of a flat gradient. */
private val grain: ImageBitmap by lazy {
    val size = 128
    val random = Random(7)
    val pixels = IntArray(size * size) {
        val v = random.nextInt(256)
        android.graphics.Color.argb(random.nextInt(18, 46), v, v, v)
    }
    Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
}
private val grainBrush by lazy { ShaderBrush(ImageShader(grain, TileMode.Repeated, TileMode.Repeated)) }

/**
 * A widget surface with a soft glow of one [Hue]. The glow rises from the bottom like light under frosted glass;
 * a hairline highlight runs along the top edge. Content stays on the neutral text ramp.
 */
fun Modifier.glow(hue: Hue, strength: Float = 1f): Modifier = this.clip(CardShape).drawBehind {
    val dark = EmberColors.dark
    drawRect(EmberColors.Surface)
    val c = hue.color
    val r = max(size.width, size.height)
    drawRect(Brush.radialGradient(listOf(c.copy(alpha = (if (dark) 0.62f else 0.55f) * strength), c.copy(alpha = 0.10f * strength), Color.Transparent),
        center = Offset(size.width * 0.5f, size.height * 1.05f), radius = r * 0.95f))
    drawRect(Brush.radialGradient(listOf(c.copy(alpha = 0.22f * strength), Color.Transparent),
        center = Offset(size.width * 0.95f, 0f), radius = r * 0.6f))
    drawRect(grainBrush, alpha = if (dark) 0.55f else 0.35f, blendMode = if (dark) BlendMode.Overlay else BlendMode.Multiply)
    val edge = if (dark) Color.White else Color.Black
    drawRoundRect(Brush.verticalGradient(listOf(edge.copy(alpha = if (dark) 0.16f else 0.08f), edge.copy(alpha = 0.03f))),
        cornerRadius = CornerRadius(24.dp.toPx()), style = Stroke(1.dp.toPx()))
}

@Composable
fun GlowCard(
    hue: Hue,
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    strength: Float = 1f,
    trailing: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val stackedHeader = LocalDensity.current.fontScale >= 1.5f
    Column(modifier.glow(hue, strength).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (title != null) {
            if (stackedHeader) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (icon != null) Icon(icon, null, Modifier.size(16.dp), tint = EmberColors.Secondary)
                        Text(title, style = MaterialTheme.typography.titleSmall, color = EmberColors.Secondary)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { trailing() }
                }
            } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (icon != null) Icon(icon, null, Modifier.size(16.dp), tint = EmberColors.Secondary)
                Text(title, style = MaterialTheme.typography.titleSmall, color = EmberColors.Secondary, modifier = Modifier.weight(1f))
                trailing()
            }
        }
        content()
    }
}

/** Quiet card for lists: neutral surface and a hairline, no glow. */
@Composable
fun PlainCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(EmberColors.Surface)
        .border(1.dp, EmberColors.Border, RoundedCornerShape(20.dp))
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

/** Segmented control: the selected option is a solid pill in the text colour. */
@Composable
fun <T> PillToggle(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.clip(CircleShape).background(EmberColors.Text.copy(alpha = 0.08f)).padding(3.dp)) {
        options.forEach { option ->
            val on = option == selected
            Box(Modifier.clip(CircleShape).background(if (on) EmberColors.Text else Color.Transparent)
                .selectable(on, role = Role.Tab) { onSelect(option) }
                .heightIn(min = 32.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                Text(label(option), style = MaterialTheme.typography.labelMedium, color = if (on) EmberColors.Background else EmberColors.Secondary)
            }
        }
    }
}

/** Round icon button with a 48dp minimum touch target and a 40dp visual circle. */
@Composable
fun RoundIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    enabled: Boolean = true,
    destructive: Boolean = false,
) {
    val bg = when {
        filled -> EmberColors.Text
        destructive -> EmberColors.Error.copy(alpha = 0.12f)
        else -> EmberColors.Text.copy(alpha = 0.08f)
    }
    val borderColor = when {
        filled -> Color.Transparent
        destructive -> EmberColors.Error.copy(alpha = 0.35f)
        else -> EmberColors.Border
    }
    val fg = when {
        filled -> EmberColors.Background
        destructive -> EmberColors.Error
        else -> EmberColors.Text
    }
    Box(
        modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .clickable(enabled = enabled, onClickLabel = description, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(bg)
                .then(if (borderColor != Color.Transparent) Modifier.border(1.dp, borderColor, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(18.dp), tint = fg)
        }
    }
}

/** Framed pill action with an optional Lucide icon and a 48dp minimum touch height. */
@Composable
fun PillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = false,
    enabled: Boolean = true,
    destructive: Boolean = false,
) {
    val content: @Composable RowScope.() -> Unit = {
        if (icon != null) {
            Icon(icon, null, Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    if (filled) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.heightIn(min = 48.dp),
            shape = CircleShape,
            colors = if (destructive) ButtonDefaults.buttonColors(
                containerColor = EmberColors.Error,
                contentColor = EmberColors.Background,
            ) else ButtonDefaults.buttonColors(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            content = content,
        )
    } else {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.heightIn(min = 48.dp),
            shape = CircleShape,
            border = BorderStroke(1.dp, if (destructive) EmberColors.Error.copy(alpha = 0.45f) else EmberColors.Border),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (destructive) EmberColors.Error.copy(alpha = 0.08f) else EmberColors.Raised.copy(alpha = 0.6f),
                contentColor = if (destructive) EmberColors.Error else EmberColors.Text,
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            content = content,
        )
    }
}

// 5x7 dot font for figures. Each row is 5 bits, most significant bit on the left.
private val glyphs: Map<Char, IntArray> = mapOf(
    '0' to intArrayOf(14, 17, 19, 21, 25, 17, 14), '1' to intArrayOf(4, 12, 4, 4, 4, 4, 14),
    '2' to intArrayOf(14, 17, 1, 2, 4, 8, 31), '3' to intArrayOf(31, 2, 4, 2, 1, 17, 14),
    '4' to intArrayOf(2, 6, 10, 18, 31, 2, 2), '5' to intArrayOf(31, 16, 30, 1, 1, 17, 14),
    '6' to intArrayOf(6, 8, 16, 30, 17, 17, 14), '7' to intArrayOf(31, 1, 2, 4, 8, 8, 8),
    '8' to intArrayOf(14, 17, 17, 14, 17, 17, 14), '9' to intArrayOf(14, 17, 17, 15, 1, 2, 12),
    ':' to intArrayOf(0, 4, 4, 0, 4, 4, 0), '.' to intArrayOf(0, 0, 0, 0, 0, 12, 12),
    '%' to intArrayOf(24, 25, 2, 4, 8, 19, 3), 'h' to intArrayOf(16, 16, 22, 25, 17, 17, 17),
    'm' to intArrayOf(0, 0, 26, 21, 21, 17, 17), 'd' to intArrayOf(1, 1, 13, 19, 17, 17, 15),
    '/' to intArrayOf(1, 1, 2, 4, 8, 16, 16), '-' to intArrayOf(0, 0, 0, 31, 0, 0, 0),
    '+' to intArrayOf(0, 4, 4, 31, 4, 4, 0), ' ' to intArrayOf(0, 0, 0, 0, 0, 0, 0),
)

/**
 * Figures drawn as a dot matrix, like an instrument readout. Unlit dots stay faintly visible.
 * Falls back to a scalable tabular [Figure] when fontScale exceeds 1.3 so large-text users never clip.
 */
@Composable
fun DotMatrix(text: String, modifier: Modifier = Modifier, dot: Dp = 4.dp, color: Color = EmberColors.Text) {
    if (LocalDensity.current.fontScale > 1.3f) {
        Figure(text, modifier, style = MaterialTheme.typography.headlineMedium, color = color)
        return
    }
    val pitch = dot * 1.45f
    val columns = text.fold(0) { acc, c -> acc + if (c == ':' || c == '.') 3 else 6 }.coerceAtLeast(1) - 1
    Canvas(modifier.size(pitch * columns, pitch * 7).semantics { contentDescription = text }) {
        val p = pitch.toPx()
        val radius = dot.toPx() / 2
        var x = 0f
        text.forEach { ch ->
            val rows = glyphs[ch.lowercaseChar()] ?: glyphs.getValue(' ')
            val narrow = ch == ':' || ch == '.'
            val cols = if (narrow) 2 else 5
            val shift = if (narrow) 1 else 0
            for (row in 0 until 7) for (col in 0 until cols) {
                val bit = rows[row] shr (4 - col - shift) and 1
                val center = Offset(x + col * p + radius, row * p + radius)
                drawCircle(if (bit == 1) color else color.copy(alpha = 0.07f), radius, center)
            }
            x += (cols + 1) * p
        }
    }
}

/**
 * Capsule bars with one highlighted bar (the current period) and a marker dot above it.
 * Null values are days without a record: they draw as a hollow ring on the baseline, never as a zero bar.
 */
@Composable
fun HighlightBars(values: List<Long?>, highlight: Int, labels: List<String>, marker: Color, modifier: Modifier = Modifier, description: String) {
    val muted = EmberColors.Muted
    val ink = EmberColors.Text
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(120.dp).semantics { contentDescription = description }) {
            val peak = (values.maxOfOrNull { it ?: 0L } ?: 0L).coerceAtLeast(1L)
            val slot = size.width / values.size.coerceAtLeast(1)
            val barWidth = (slot * 0.58f).coerceAtMost(28.dp.toPx())
            val top = 14.dp.toPx()
            values.forEachIndexed { i, value ->
                val cx = i * slot + slot / 2
                if (value == null) {
                    drawCircle(muted.copy(alpha = 0.6f), 3.dp.toPx(), Offset(cx, size.height - 4.dp.toPx()), style = Stroke(1.dp.toPx()))
                } else {
                    val h = ((size.height - top) * value / peak).coerceAtLeast(barWidth)
                    val on = i == highlight
                    drawRoundRect(if (on) ink else ink.copy(alpha = 0.16f), Offset(cx - barWidth / 2, size.height - h), Size(barWidth, h), CornerRadius(barWidth / 2))
                    if (on) drawCircle(marker, 4.dp.toPx(), Offset(cx, size.height - h - 9.dp.toPx()))
                }
            }
        }
        if (labels.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            labels.forEachIndexed { i, label ->
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    color = if (i == highlight) EmberColors.Text else EmberColors.Muted)
            }
        }
    }
}

/** Progress ring with tick marks, for timers and page goals. */
@Composable
fun GlowRing(progress: Float, hue: Hue, modifier: Modifier = Modifier, stroke: Dp = 10.dp, content: @Composable BoxScope.() -> Unit = {}) {
    val track = EmberColors.Text.copy(alpha = 0.10f)
    val ink = hue.color
    val tick = EmberColors.Text.copy(alpha = 0.22f)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val w = stroke.toPx()
            val inset = w / 2 + 10.dp.toPx()
            val arcSize = Size(size.minDimension - inset * 2, size.minDimension - inset * 2)
            val topLeft = Offset((size.width - arcSize.width) / 2, (size.height - arcSize.height) / 2)
            val center = Offset(size.width / 2, size.height / 2)
            val outer = size.minDimension / 2
            for (i in 0 until 60) {
                val a = Math.toRadians(i * 6.0 - 90)
                val len = if (i % 5 == 0) 6.dp.toPx() else 3.dp.toPx()
                val from = Offset(center.x + (outer - 1.dp.toPx()) * kotlin.math.cos(a).toFloat(), center.y + (outer - 1.dp.toPx()) * kotlin.math.sin(a).toFloat())
                val to = Offset(center.x + (outer - len) * kotlin.math.cos(a).toFloat(), center.y + (outer - len) * kotlin.math.sin(a).toFloat())
                drawLine(tick, from, to, 1.dp.toPx(), StrokeCap.Round)
            }
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(w))
            val sweep = 360f * progress.coerceIn(0f, 1f)
            if (sweep > 0f) {
                drawArc(ink, -90f, sweep, false, topLeft, arcSize, style = Stroke(w, cap = StrokeCap.Round))
                val a = Math.toRadians((sweep - 90).toDouble())
                val r = arcSize.width / 2
                drawCircle(Color.White, w * 0.42f, Offset(center.x + r * kotlin.math.cos(a).toFloat(), center.y + r * kotlin.math.sin(a).toFloat()))
            }
        }
        content()
    }
}

/** A grid of dots where [lit] of [total] are on. Used for the practice pool (one dot per hour of the next 100). */
@Composable
fun DotGrid(lit: Int, total: Int, columns: Int, color: Color, modifier: Modifier = Modifier, description: String) {
    val off = EmberColors.Text.copy(alpha = 0.10f)
    val rows = (total + columns - 1) / columns
    Canvas(modifier.fillMaxWidth().aspectRatio(columns.toFloat() / rows).semantics { contentDescription = description }) {
        val pitch = size.width / columns
        val r = pitch * 0.30f
        for (i in 0 until total) {
            val cx = (i % columns) * pitch + pitch / 2
            val cy = (i / columns) * pitch + pitch / 2
            drawCircle(if (i < lit) color else off, r, Offset(cx, cy))
        }
    }
}

/** Big figure in the display face with tabular digits. */
@Composable
fun Figure(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.displayMedium, color: Color = EmberColors.Text) {
    Text(text, modifier, style = style.copy(fontFeatureSettings = "tnum"), color = color)
}

/** Muted single line for counts and meta, in the mono face. */
@Composable
fun Meta(text: String, modifier: Modifier = Modifier, color: Color = EmberColors.Muted) {
    Text(text, modifier, style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, fontFeatureSettings = "tnum"), color = color)
}
