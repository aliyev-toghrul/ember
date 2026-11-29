package dev.toghrul.ember.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun Flame(modifier: Modifier = Modifier, bright: Boolean = true) {
    val orange = if (bright) EmberColors.Orange else EmberColors.Muted
    Canvas(modifier) {
        val s = size.minDimension / 100f
        scale(s, s, pivot = Offset.Zero) {
            drawCircle(Brush.radialGradient(listOf(orange.copy(alpha = 0.15f), Color.Transparent), Offset(50f, 53f), 48f), 48f, Offset(50f, 53f))
            val outer = Path().apply {
                moveTo(56f, 8f); cubicTo(69f, 30f, 42f, 32f, 50f, 52f)
                cubicTo(58f, 46f, 62f, 39f, 65f, 33f)
                cubicTo(83f, 52f, 86f, 65f, 76f, 81f)
                cubicTo(65f, 99f, 34f, 96f, 25f, 78f)
                cubicTo(15f, 59f, 30f, 42f, 38f, 30f)
                cubicTo(34f, 47f, 40f, 52f, 43f, 52f)
                cubicTo(35f, 33f, 51f, 25f, 56f, 8f); close()
            }
            drawPath(outer, Brush.verticalGradient(listOf(EmberColors.Gold, orange, Color(0xFFD44624)), 10f, 93f))
            val inner = Path().apply {
                moveTo(53f, 56f); cubicTo(63f, 67f, 67f, 75f, 61f, 82f)
                cubicTo(53f, 91f, 41f, 84f, 42f, 76f)
                cubicTo(43f, 68f, 50f, 65f, 53f, 56f); close()
            }
            drawPath(inner, EmberColors.Gold)
        }
    }
}

@Composable
fun ScreenHeader(title: String, subtitle: String? = null, back: (() -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (back != null) RoundIcon(Lucide.ArrowLeft, "Back", back)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            if (subtitle != null) Meta(subtitle)
        }
        trailing()
    }
}

@Composable
fun SectionTitle(title: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (trailing != null) Meta(trailing)
    }
}

@Composable
fun StatValue(value: Int, label: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value.toString(), fontFamily = GeistMono, fontWeight = FontWeight.Medium, fontSize = 28.sp,
            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"))
        Meta(label)
    }
}

@Composable
fun ActivityHeatmap(dates: Set<LocalDate>, today: LocalDate) {
    val start = today.minusDays(83)
    val count = dates.count { it >= start && it <= today }
    Column {
        Row(Modifier.fillMaxWidth().semantics { contentDescription = "$count completed days in the last 12 weeks" }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(12) { week ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(7) { day ->
                        val date = start.plusDays((week * 7 + day).toLong())
                        Box(Modifier.fillMaxWidth().aspectRatio(1f).background(
                            if (date in dates) EmberColors.Orange else EmberColors.Raised, RoundedCornerShape(4.dp)))
                    }
                }
            }
        }
        Meta("$count completed days in the last 12 weeks", Modifier.padding(top = 12.dp))
    }
}

fun displayDate(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))

val taskSymbols = listOf("</>", "ML", "λ", "{ }", "Σ", ">_")

@Composable
fun TaskSymbol(index: Int, accent: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(40.dp).background(accent.copy(alpha = 0.12f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
        Text(taskSymbols.getOrElse(index) { "</>" }, color = accent, fontFamily = GeistMono, fontWeight = FontWeight.Medium, fontSize = 13.sp)
    }
}

/**
 * Numeric stepper for optional values. `null` is shown as "Not recorded" and is a different state from any number;
 * "Skip" returns to it.
 */
@Composable
fun TickRulerStepper(label: String, value: Int?, range: IntRange, onChange: (Int?) -> Unit,
                     modifier: Modifier = Modifier, step: Int = 1, startAt: Int = (range.first + range.last) / 2, enabled: Boolean = true) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = EmberColors.Secondary)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RoundIcon(Lucide.Minus, "Lower $label", { onChange(value?.let { (it - step).coerceIn(range) } ?: startAt) },
                enabled = enabled && value != range.first)
            Text(value?.toString() ?: "Not recorded", modifier = Modifier.weight(1f).semantics { contentDescription = "$label: ${value ?: "not recorded"}" },
                textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = if (value == null) EmberColors.Muted else EmberColors.Text)
            RoundIcon(Lucide.Plus, "Raise $label", { onChange(value?.let { (it + step).coerceIn(range) } ?: startAt) },
                enabled = enabled && value != range.last)
            PillButton("Skip", { onChange(null) }, enabled = enabled && value != null,
                modifier = Modifier.semantics { contentDescription = "Skip $label" })
        }
    }
}
