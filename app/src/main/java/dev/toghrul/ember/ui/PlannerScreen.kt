package dev.toghrul.ember.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenHeader("Next-task planner", back = back)
        }

        item {
            BentoCard(title = "Available time & current energy") {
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
                Button(
                    onClick = {
                        model.saveAvailableTime(mins, state.today, budgetNote) { budgetNote = "" }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Log ${mins}m available time for today") }
            }
        }

        if (todayBudgets.isNotEmpty()) {
            item {
                BentoCard(title = "Today's logged capacity", trailing = "${todayBudgets.sumOf { it.availableMinutes }}m") {
                    todayBudgets.forEach { entry ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "${entry.availableMinutes}m" + (entry.note?.let { " · $it" } ?: ""),
                                style = figures,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { model.deleteAvailableTime(entry.id) }) { Text("Remove") }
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
                BentoCard(title = "No active tasks") {
                    Text("Create a local task or sync Google Tasks to get next-task recommendations.", color = EmberColors.Muted)
                }
            }
        }

        items(recommendations, key = { it.task.id }) { rec ->
            val priority = TaskPriority.fromValue(rec.task.priority)
            val sourceLabel = if (rec.task.sourceProvider == TaskSourceProvider.GOOGLE_TASKS) "Google Tasks" else "Local"
            BentoCard(
                title = rec.task.name,
                trailing = "$sourceLabel · ${priority.name.lowercase().replaceFirstChar { it.uppercase() }}",
            ) {
                if (rec.task.dueDate != null) {
                    Text("Due ${rec.task.dueDate}", style = figures, color = EmberColors.Gold)
                }
                Text(rec.rationale, style = MaterialTheme.typography.bodyMedium, color = EmberColors.Muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { startFocus(rec.task.id) }) { Text("Start focus") }
                    OutlinedButton(onClick = { openTask(rec.task.id) }) { Text("Details") }
                }
            }
        }
    }
}
