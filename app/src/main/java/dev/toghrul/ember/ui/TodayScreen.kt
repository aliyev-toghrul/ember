package dev.toghrul.ember.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.data.EmberState
import dev.toghrul.ember.domain.*

@Composable
fun TodayScreen(state: EmberState, openTask: (String) -> Unit, start: (String) -> Unit,
    openWork: (String) -> Unit, progress: () -> Unit, recall: () -> Unit,
    addTask: () -> Unit, settings: () -> Unit, complete: (String, Boolean) -> Unit,
    usage: UsagePanelState? = null, refreshUsage: () -> Unit = {}, setupUsage: () -> Unit = {},
    coreReadFailed: Boolean = false, retryCore: () -> Unit = {}) {
    val tasks = state.tasks.filter { !it.archived }
    val continuing = tasks.filter { task -> currentNextStep(task.id, state.nextSteps) != null || state.growth.outcomes.any { it.taskId == task.id && it.activeSlot == 1 } || state.growth.work.any { w -> w.savedAtMs != null && state.sessions.any { it.id == w.sessionId && it.taskId == task.id } } }
        .sortedByDescending { task -> state.sessions.filter { it.taskId == task.id }.maxOfOrNull { it.startedAtMs } ?: 0 }.take(3)
    val due = state.growth.prompts.count { p -> !p.archived && p.nextDate != null && p.nextDate <= state.today.toString() && state.sessions.any { s -> s.id == p.sourceSessionId && tasks.any { it.id == s.taskId } } }
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column { Text(state.today.toString(), color = EmberColors.Muted); Text("Today", style = MaterialTheme.typography.headlineLarge) }
            TextButton(onClick = settings) { Text("Settings") }
        } }
        if (coreReadFailed) item { GrowthCard { Text("Could not read saved Ember data. Any previous data is retained."); TextButton(onClick = retryCore) { Text("Retry saved data") } } }
        if (state.loading) item { CircularProgressIndicator() }
        if (continuing.isNotEmpty()) item { SectionTitle("Pick up where you left off") }
        items(continuing, key = { "continue:${it.id}" }) { task ->
            val outcome = state.growth.outcomes.firstOrNull { it.taskId == task.id && it.activeSlot == 1 }
            val milestone = state.growth.milestones.firstOrNull { it.outcomeId == outcome?.id && it.currentSlot == 1 }
            val latest = state.growth.work.filter { w -> w.savedAtMs != null && state.sessions.any { it.id == w.sessionId && it.taskId == task.id } }.maxByOrNull { it.savedAtMs!! }
            GrowthCard(task.name) {
                Text(milestone?.title ?: outcome?.title ?: "Your next step", style = MaterialTheme.typography.titleLarge)
                Text(currentNextStep(task.id, state.nextSteps)?.text ?: "Choose a concrete first step before starting.")
                if (milestone != null) Text("Done means: ${milestone.finishCondition}", color = EmberColors.Muted)
                if (latest?.blocker?.isNotBlank() == true) Text("Left unresolved: ${latest.blocker}", color = EmberColors.Gold)
                Button(onClick = { start(task.id) }, modifier = Modifier.fillMaxWidth()) { Text("Continue ${task.name}") }
                if (latest != null) TextButton(onClick = { openWork(latest.sessionId) }) { Text("Previous work") }
            }
        }
        if (due > 0) item { OutlinedButton(onClick = recall, modifier = Modifier.fillMaxWidth()) { Text("$due questions ready to revisit") } }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Your tasks", style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = addTask) { Text("New task") }
        } }
        if (tasks.isEmpty() && !state.loading) item { GrowthCard { Text("Start with one small commitment."); Button(onClick = addTask) { Text("Create your first task") } } }
        items(tasks, key = { it.id }) { task ->
            val stats = statistics(task, state.completions, state.today)
            GrowthCard {
                TextButton(onClick = { openTask(task.id) }) { Text(task.name, style = MaterialTheme.typography.titleMedium) }
                Text("${stats.current} day streak · ${stats.total} recorded days", color = EmberColors.Muted)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { start(task.id) }) { Text("Focus") }
                    OutlinedButton(onClick = { complete(task.id, !stats.completedToday) }) { Text(if (stats.completedToday) "Undo today" else "Complete today") }
                }
            }
        }
        if (usage != null) item { UsageSummary(usage, refreshUsage, setupUsage) }
        item { TextButton(onClick = progress) { Text("Explore your progress") } }
    }
}
