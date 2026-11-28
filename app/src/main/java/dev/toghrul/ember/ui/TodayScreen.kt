package dev.toghrul.ember.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.data.EmberState
import dev.toghrul.ember.domain.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(state: EmberState, openTask: (String) -> Unit, start: (String) -> Unit,
    openWork: (String) -> Unit, progress: () -> Unit, recall: () -> Unit,
    addTask: () -> Unit, settings: () -> Unit, complete: (String, Boolean) -> Unit,
    usage: UsagePanelState? = null, refreshUsage: () -> Unit = {}, setupUsage: () -> Unit = {},
    coreReadFailed: Boolean = false, retryCore: () -> Unit = {},calendar:(()->Unit)?=null,openUsageDay:(()->Unit)?=null,
    openAnalytics: (() -> Unit)? = null, openPlanner: (() -> Unit)? = null) {
    val tasks = state.tasks.filter { !it.archived }
    val continuing = tasks.filter { task -> currentNextStep(task.id, state.nextSteps) != null || state.growth.outcomes.any { it.taskId == task.id && it.activeSlot == 1 } || state.growth.work.any { w -> w.savedAtMs != null && state.sessions.any { it.id == w.sessionId && it.taskId == task.id } } }
        .sortedByDescending { task -> state.sessions.filter { it.taskId == task.id }.maxOfOrNull { it.startedAtMs } ?: 0 }.take(3)
    val due = state.growth.prompts.count { p -> !p.archived && p.nextDate != null && p.nextDate <= state.today.toString() && state.sessions.any { s -> s.id == p.sourceSessionId && tasks.any { it.id == s.taskId } } }
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Column(Modifier.fillMaxWidth().background(
                Brush.verticalGradient(listOf(EmberColors.Raised, EmberColors.Background)),
                RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
            ).padding(20.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(state.today.format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.ENGLISH)),
                        color = EmberColors.Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = settings) { Text("Settings") }
                }
                Text("Today", style = MaterialTheme.typography.headlineLarge, fontSize = 40.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (calendar != null) TextButton(onClick = calendar) { Text("Calendar") }
                    if (openAnalytics != null) TextButton(onClick = openAnalytics) { Text("Analytics") }
                    if (openPlanner != null) TextButton(onClick = openPlanner) { Text("Plan next") }
                }
                if (tasks.isNotEmpty()) {
                    val done = tasks.count { statistics(it, state.completions, state.today).completedToday }
                    Spacer(Modifier.height(20.dp))
                    LinearProgressIndicator(progress = { done.toFloat() / tasks.size }, modifier = Modifier.fillMaxWidth(),
                        color = EmberColors.Orange, trackColor = EmberColors.Raised)
                    Text("$done of ${tasks.size} completed", style = MaterialTheme.typography.bodyMedium,
                        color = EmberColors.Gold, modifier = Modifier.padding(top = 10.dp))
                }
            }
        }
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
        item { FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Your tasks", style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = addTask) { Text("New task") }
        } }
        if (tasks.isEmpty() && !state.loading) item { GrowthCard { Text("Start with one small commitment."); Button(onClick = addTask) { Text("Create your first task") } } }
        items(tasks, key = { it.id }) { task ->
            val stats = statistics(task, state.completions, state.today)
            val accent = EmberColors.accent(task.accent)
            Surface(color = if (stats.completedToday) EmberColors.Raised else EmberColors.Surface,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, if (stats.completedToday) accent.copy(alpha = 0.65f) else EmberColors.Border),
                modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (LocalDensity.current.fontScale < 1.5f) TaskSymbol(task.icon, accent)
                        TextButton(onClick = { openTask(task.id) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(8.dp)) {
                            Text(task.name, style = MaterialTheme.typography.titleMedium, color = EmberColors.Text)
                        }
                    }
                    val metaParts = buildList {
                        add("${stats.current} day streak · ${stats.total} recorded days")
                        if (task.priority != TaskPriority.MEDIUM.value) {
                            add(TaskPriority.fromValue(task.priority).name.lowercase().replaceFirstChar { it.uppercase() })
                        }
                        if (task.dueDate != null) add("Due ${task.dueDate}")
                        if (task.sourceProvider == TaskSourceProvider.GOOGLE_TASKS) add("Google Tasks")
                    }
                    Text(metaParts.joinToString(" · "), color = EmberColors.Muted)
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton(onClick = { start(task.id) }) { Text("Focus") }
                        OutlinedButton(onClick = { complete(task.id, !stats.completedToday) }) {
                            Text(if (stats.completedToday) "Undo today" else "Complete today")
                        }
                    }
                }
            }
        }
        if (usage != null) item { UsageSummary(usage, refreshUsage, setupUsage,openUsageDay) }
        item { TextButton(onClick = progress) { Text("Explore your progress") } }
    }
}
