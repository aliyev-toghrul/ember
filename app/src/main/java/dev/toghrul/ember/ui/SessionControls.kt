package dev.toghrul.ember.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.data.CheckInValues
import dev.toghrul.ember.domain.*

internal fun enumLabel(value: Enum<*>) = value.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }

/** Single optional choice. Tapping the selected chip clears it back to "not recorded". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T : Enum<T>> OptionalChoice(label: String, options: List<T>, selected: T?, onSelect: (T?) -> Unit, enabled: Boolean = true) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                FilterChip(selected = selected == option, onClick = { onSelect(if (selected == option) null else option) },
                    enabled = enabled, label = { Text(enumLabel(option)) })
            }
        }
    }
}

/** Ratings and outcome recorded after (or while) working. Every field is optional. */
@Composable
fun CheckInEditor(values: CheckInValues, onChange: (CheckInValues) -> Unit, enabled: Boolean = true) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TickRulerStepper("Difficulty (1–5)", values.difficulty, 1..5, { onChange(values.copy(difficulty = it)) }, enabled = enabled)
        TickRulerStepper("Focus (1–5)", values.focus, 1..5, { onChange(values.copy(focus = it)) }, enabled = enabled)
        TickRulerStepper("Starting energy (1–5)", values.startingEnergy, 1..5, { onChange(values.copy(startingEnergy = it)) }, enabled = enabled)
        TickRulerStepper("Ending energy (1–5)", values.endingEnergy, 1..5, { onChange(values.copy(endingEnergy = it)) }, enabled = enabled)
        OptionalChoice("Outcome", SessionOutcome.entries, values.outcome, { onChange(values.copy(outcome = it)) }, enabled)
        OptionalChoice("Goal", HybridGoalTag.entries, values.goal, { onChange(values.copy(goal = it)) }, enabled)
    }
}

internal fun checkInSummary(s: SessionRecord): String {
    fun shown(value: Any?) = value?.toString() ?: "Not recorded"
    return listOf(
        "Difficulty: ${shown(s.difficultyRating)}", "Focus: ${shown(s.focusRating)}",
        "Energy: ${shown(s.startingEnergy)} → ${shown(s.endingEnergy)}",
        "Outcome: ${s.outcome?.let(::enumLabel) ?: "Not recorded"}", "Goal: ${s.hybridGoalTag?.let(::enumLabel) ?: "Not recorded"}",
        "Expected: ${s.expectedDurationMs?.let { "${it / 60_000} min" } ?: "Not recorded"}",
        "Breaks: ${s.breakDurationMs?.let { "${it / 60_000} min" } ?: "Not recorded"}",
        "Interruptions: ${shown(s.interruptionCount)}",
    ).joinToString("\n")
}
