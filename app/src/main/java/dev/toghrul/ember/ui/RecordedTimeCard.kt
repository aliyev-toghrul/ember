package dev.toghrul.ember.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.data.EmberState
import dev.toghrul.ember.data.androidClock
import dev.toghrul.ember.domain.*
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordedTimeCard(state: EmberState) {
    var range by rememberSaveable { mutableStateOf(TimeRange.TODAY) }
    val context = LocalContext.current
    val summary = remember(state.sessions, state.today, range) {
        recordedTime(state.sessions, rangeStart(range, state.today), state.today, ZoneId.systemDefault(), androidClock(context))
    }
    val day = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    val figures = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
    GlowCard(Hue.Focus, Modifier.fillMaxWidth(), title = "Recorded focus time", icon = Lucide.Clock) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimeRange.entries.forEach { option -> FilterChip(selected = range == option, onClick = { range = option }, label = { Text(enumLabel(option)) }) }
        }
        Text(summary.activeMs?.let(::formatDuration) ?: "No record",
            style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"))
        Text("n = ${summary.sessions} sessions · " + if (summary.first == summary.last) day.format(summary.first) else "${day.format(summary.first)} – ${day.format(summary.last)}",
            style = figures, color = EmberColors.Muted)
        if (summary.days.size > 1) {
            val peak = summary.days.maxOf { it.activeMs ?: 0 }.coerceAtLeast(1)
            val recorded = summary.days.count { it.activeMs != null }
            val bar = EmberColors.Text
            val gap = EmberColors.Muted
            Canvas(Modifier.fillMaxWidth().height(96.dp).semantics {
                contentDescription = "Daily recorded time. $recorded of ${summary.days.size} days have a record."
            }) {
                val slot = size.width / summary.days.size
                summary.days.forEachIndexed { index, entry ->
                    val x = index * slot + slot * 0.15f
                    val value = entry.activeMs
                    // A hollow dot marks a day without a record, so it never reads as a zero-height bar.
                    if (value == null) drawCircle(gap, radius = 2.dp.toPx(), center = Offset(x + slot * 0.35f, size.height - 3.dp.toPx()),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                    else {
                        val height = (size.height * value / peak).coerceAtLeast(3.dp.toPx())
                        drawRect(bar, Offset(x, size.height - height), Size(slot * 0.7f, height))
                    }
                }
            }
            Text("Tallest day: ${formatDuration(summary.days.maxOf { it.activeMs ?: 0 })} · ○ no record", style = figures, color = EmberColors.Muted)
        }
        summary.byTask.take(5).forEach { (taskId, ms) ->
            Row(Modifier.fillMaxWidth()) {
                Text(state.tasks.firstOrNull { it.id == taskId }?.name ?: "Removed task", Modifier.weight(1f))
                Text(formatDuration(ms), style = figures)
            }
        }
    }
}

/**
 * Lifetime recorded hours per task against a 10,000-hour reference line (popularised by Gladwell's Outliers).
 * It counts recorded time only and makes no claim about skill.
 */
@Composable
fun PracticePoolCard(state: EmberState) {
    val context = LocalContext.current
    val pools = remember(state.sessions, state.tasks) { topicPools(state.sessions, state.tasks, androidClock(context)) }
    val figures = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
    GlowCard(Hue.Practice, Modifier.fillMaxWidth(), title = "Practice pool · 10,000 h reference", icon = Lucide.Hourglass) {
        if (pools.isEmpty()) Text("No focus time recorded yet.", color = EmberColors.Muted)
        pools.take(8).forEach { pool ->
            val name = pool.topic
            Column(Modifier.fillMaxWidth().semantics {
                contentDescription = "$name: ${String.format(Locale.ENGLISH, "%.1f", pool.hours)} hours recorded across ${pool.sessions} sessions"
            }) {
                Row(Modifier.fillMaxWidth()) {
                    Text(name, Modifier.weight(1f))
                    Text(String.format(Locale.ENGLISH, "%,.1f h", pool.hours), style = figures)
                }
                // One dot per hour of the current 100-hour block; the share of 10,000 h is in the line below.
                DotGrid((pool.hours % 100).toInt(), 100, 20, EmberColors.Text, Modifier.padding(vertical = 6.dp),
                    description = "${(pool.hours % 100).toInt()} of 100 hours in the current block")
                Text("n = ${pool.sessions} sessions${if (pool.taskIds.size > 1) " · ${pool.taskIds.size} tasks" else ""} · ${String.format(Locale.ENGLISH, "%.2f", pool.shareOfPool * 100)}% of 10,000 h",
                    style = figures, color = EmberColors.Muted)
            }
        }
        Text("Tasks named “Topic: …” share a pool, e.g. “ML: Learn XGBoost” and “ML: Read a paper” both count toward ML. Recorded time only; hours alone do not measure skill.",
            color = EmberColors.Muted, style = MaterialTheme.typography.bodySmall)
    }
}
