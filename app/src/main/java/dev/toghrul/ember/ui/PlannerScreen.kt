package dev.toghrul.ember.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.data.EmberState
import dev.toghrul.ember.data.EmberViewModel
import dev.toghrul.ember.domain.*
import java.time.ZoneId

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannerScreen(
    state: EmberState,
    model: EmberViewModel,
    back: () -> Unit,
    startFocus: (String) -> Unit,
    openTask: (String) -> Unit,
) {
    var availableMinutes by rememberSaveable { mutableStateOf<Int?>(45) }
    var currentEnergy by rememberSaveable { mutableStateOf<Int?>(null) }
    var budgetNote by rememberSaveable { mutableStateOf("") }

    val mins = (availableMinutes ?: 30).coerceIn(1, MAX_SESSION_MINUTES)
    val recommendations = remember(state.tasks, state.sessions, state.preferences, mins, currentEnergy, state.today) {
        TaskRecommender.recommend(
            tasks = state.tasks,
            sessions = state.sessions,
            preferences = state.preferences,
            availableMinutes = mins,
            currentEnergy = currentEnergy,
            today = state.today,
            zone = ZoneId.systemDefault(),
        )
    }
    val todayBudgets = state.availableTimeEntries.filter { it.date == state.today.toString() }
    val figures = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader("Next-task planner", "Match work to available time", back = back)
        }

        item {
            GlowCard(Hue.Plan, Modifier.fillMaxWidth(), title = "Available time & current energy", icon = Lucide.ListTodo, strength = 0.85f) {
                TickRulerStepper(
                    label = "Available time (minutes)",
                    value = availableMinutes,
                    range = 5..480,
                    step = 5,
                    startAt = 30,
                    onChange = { availableMinutes = it },
                )
                TickRulerStepper(
                    label = "Current energy (1–5, optional)",
                    value = currentEnergy,
                    range = 1..5,
                    step = 1,
                    startAt = 3,
                    onChange = { currentEnergy = it },
                )
                OutlinedTextField(
                    value = budgetNote,
                    onValueChange = { if (it.length <= 200) budgetNote = it },
                    label = { Text("Window note (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                PillButton(
                    label = "Log ${mins}m available time for today",
                    onClick = { model.saveAvailableTime(mins, state.today, budgetNote) { budgetNote = "" } },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Lucide.Clock,
                    filled = true,
                )
            }
        }

        if (todayBudgets.isNotEmpty()) {
            item {
                PlainCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Today's logged capacity", style = MaterialTheme.typography.titleSmall, color = EmberColors.Secondary, modifier = Modifier.weight(1f))
                        Meta("${todayBudgets.sumOf { it.availableMinutes }}m")
                    }
                    todayBudgets.forEach { entry ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "${entry.availableMinutes}m" + (entry.note?.let { " · $it" } ?: ""),
                                style = figures,
                                modifier = Modifier.weight(1f),
                            )
                            RoundIcon(Lucide.X, "Remove ${entry.availableMinutes}m entry", { model.deleteAvailableTime(entry.id) })
                        }
                    }
                }
            }
        }

        item {
            SectionTitle("Recommended next tasks", "6-signal ranking")
        }

        if (recommendations.isEmpty()) {
            item {
                PlainCard(Modifier.fillMaxWidth()) {
                    Text("No active tasks", style = MaterialTheme.typography.titleMedium)
                    Text("Create a local task or sync Google Tasks to get next-task recommendations.", color = EmberColors.Muted)
                }
            }
        }

        items(recommendations, key = { it.task.id }) { rec ->
            val priority = TaskPriority.fromValue(rec.task.priority)
            val sourceLabel = if (rec.task.sourceProvider == TaskSourceProvider.GOOGLE_TASKS) "Google Tasks" else "Local"
            PlainCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(rec.task.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Meta("$sourceLabel · ${priority.name.lowercase().replaceFirstChar { it.uppercase() }}")
                }
                if (rec.task.dueDate != null) {
                    Meta("Due ${rec.task.dueDate}", color = EmberColors.Gold)
                }
                Text(rec.rationale, style = MaterialTheme.typography.bodyMedium, color = EmberColors.Secondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Start focus", { startFocus(rec.task.id) }, icon = Lucide.Play, filled = true)
                    PillButton("Details", { openTask(rec.task.id) }, icon = Lucide.ChevronRight)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
