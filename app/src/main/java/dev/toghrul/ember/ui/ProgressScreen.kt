package dev.toghrul.ember.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.data.*
import dev.toghrul.ember.domain.*

@Composable
fun ProgressScreen(state: EmberState, model: EmberViewModel, error: String?, start: (String) -> Unit,
    openWork: (String) -> Unit, openTask: (String) -> Unit, leaderboard: () -> Unit,calendar:(()->Unit)?=null) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var createFor by rememberSaveable { mutableStateOf<String?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var showTasks by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val outcome = state.growth.outcomes.firstOrNull { it.id == selected }
    BackHandler(enabled = selected != null) { selected = null }
    val task = state.tasks.firstOrNull { it.id == outcome?.taskId }
    val milestones = state.growth.milestones.filter { it.outcomeId == outcome?.id && !it.archived }.sortedBy { it.position }
    val editable = task != null && !task.archived && outcome?.activeSlot == 1
    fun perform(block: suspend EmberStore.() -> Unit) { busy = true; model.growthAction({ busy = false }, block) }
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { ScreenHeader(if (outcome == null) "Progress" else "Your roadmap", back = if (outcome == null) null else ({ selected = null })) }
        if (outcome == null) {
            if(calendar!=null) item {TextButton(onClick=calendar){Text("Calendar and day insights")}}
            item { Text("Your work, its results, and where to go next.", color = EmberColors.Muted) }
            items(state.growth.outcomes, key = { it.id }) { o ->
                val owner = state.tasks.firstOrNull { it.id == o.taskId }
                val steps = state.growth.milestones.filter { it.outcomeId == o.id && !it.archived }
                GrowthCard(owner?.name) {
                    Text(o.title, style = MaterialTheme.typography.titleLarge)
                    Text("${steps.count { it.completed }} of ${steps.size} milestones completed", color = EmberColors.Muted)
                    if (o.completed || o.archived || owner?.archived == true) Text(if (o.completed) "Completed roadmap" else "Archived", color = EmberColors.Gold)
                    Button(onClick = { selected = o.id }) { Text("Open roadmap") }
                }
            }
            item {
                OutlinedButton(onClick = { showTasks = !showTasks }, modifier = Modifier.fillMaxWidth()) { Text("Add a roadmap (optional)") }
                if (showTasks) Column {
                    Text("Choose an existing task", color = EmberColors.Muted)
                    state.tasks.filter { !it.archived && state.growth.outcomes.none { o -> o.taskId == it.id && o.activeSlot == 1 } }.forEach { t ->
                        TextButton(onClick = { createFor = t.id }) { Text(t.name) }
                    }
                    if (state.tasks.none { !it.archived }) Text("Create a task in Today first.")
                }
            }
            item { SectionTitle("Recent work", "Recorded activity") }
            val recent = state.sessions.filter { it.kind == SessionKind.FOCUS && (it.title.isNotBlank() || it.note.isNotBlank() || state.growth.work.any { w -> w.sessionId == it.id && w.savedAtMs != null }) }.sortedByDescending { it.startedAtMs }.take(50)
            if (recent.isEmpty()) item { Text("Saved Notebook entries and work records will appear here. Start a focus session from Today.", color = EmberColors.Muted) }
            items(recent, key = { "work:${it.id}" }) { s ->
                val w = state.growth.work.firstOrNull { it.sessionId == s.id }
                GrowthCard(state.tasks.firstOrNull { it.id == s.taskId }?.name) {
                    Text(s.title.ifBlank { "Work session" }, style = MaterialTheme.typography.titleMedium)
                    if (s.note.isNotBlank()) Text(s.note.take(200), color = EmberColors.Muted)
                    if (w != null && w.assistance != Assistance.NOT_RECORDED) Text(w.assistance.label(), color = EmberColors.Gold)
                    TextButton(onClick = { openWork(s.id) }) { Text("Open work record") }
                }
            }
            items(state.nextSteps.filter { it.completed }.take(20), key = { "step:${it.id}" }) { step ->
                GrowthCard("Completed next step · ${state.tasks.firstOrNull { it.id == step.taskId }?.name.orEmpty()}") {
                    Text(step.text); TextButton(onClick = { openTask(step.taskId) }) { Text("Open task") }
                }
            }
            item { TextButton(onClick = leaderboard) { Text("Leaderboard") } }
        } else {
            item {
                Text(task?.name.orEmpty(), color = EmberColors.Gold)
                Text(outcome.title, style = MaterialTheme.typography.headlineMedium)
                Text("${milestones.count { it.completed }} of ${milestones.size} milestones completed", color = EmberColors.Muted)
                Text("Completion records your decision, not a measurement of mastery.", style = MaterialTheme.typography.bodySmall, color = EmberColors.Muted)
            }
            items(milestones, key = { it.id }) { m ->
                GrowthCard(if (m.completed) "Completed" else if (m.currentSlot == 1) "Current milestone" else "${m.position + 1} · Next in roadmap") {
                    Text(m.title, style = MaterialTheme.typography.titleLarge)
                    Text("Done means: ${m.finishCondition}")
                    val evidence = state.growth.work.filter { it.milestoneId == m.id && it.savedAtMs != null }
                    if (evidence.isEmpty()) Text("No work attached yet", color = EmberColors.Muted)
                    evidence.forEach { w -> TextButton(onClick = { openWork(w.sessionId) }) { Text(state.sessions.firstOrNull { it.id == w.sessionId }?.title?.ifBlank { "Saved work" } ?: "Saved work") } }
                    if (editable) {
                        if (!m.completed && m.currentSlot != 1) OutlinedButton(enabled = !busy, onClick = { perform { changeMilestone(m, select = true) } }) { Text("Work on this next") }
                        if (m.currentSlot == 1) Button(onClick = { start(task!!.id) }) { Text("Continue focus") }
                        TextButton(enabled = !busy, onClick = { perform { changeMilestone(m, completed = !m.completed) } }) { Text(if (m.completed) "Reopen milestone" else "Mark milestone complete") }
                    }
                }
            }
            if (editable) item {
                OutlinedButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) { Text("Add milestone") }
                if (milestones.isNotEmpty() && milestones.all { it.completed }) Button(enabled = !busy, onClick = { perform { changeOutcome(outcome, true) } }) { Text("Mark roadmap complete") }
                TextButton(enabled = !busy, onClick = { perform { changeOutcome(outcome, false, archived = true) } }) { Text("Archive roadmap") }
            }
            else if (task?.archived == false) item { OutlinedButton(enabled = !busy, onClick = { perform { changeOutcome(outcome, false) } }) { Text("Reopen roadmap") } }
        }
    }
    if (createFor != null || adding) {
        val taskId = createFor
        key(taskId, adding, outcome?.id) {
            var title by rememberSaveable { mutableStateOf("") }
            var step by rememberSaveable { mutableStateOf("") }
            var condition by rememberSaveable { mutableStateOf("") }
            AlertDialog(onDismissRequest = { if (!busy) { createFor = null; adding = false } },
                title = { Text(if (adding) "Add milestone" else "Create roadmap") },
                text = { Column(Modifier.imePadding().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!adding) GrowthField(title, { title = it }, "Outcome", 120, enabled = !busy)
                    GrowthField(step, { step = it }, "Milestone", 120, enabled = !busy)
                    GrowthField(condition, { condition = it }, "Done means", 1000, 3, !busy)
                    Text("Choose your own milestones. Nothing is marked complete automatically.", color = EmberColors.Muted)
                    if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
                } },
                confirmButton = { TextButton(enabled = !busy && step.isNotBlank() && condition.isNotBlank() && (adding || title.isNotBlank()), onClick = {
                    busy = true
                    model.growthAction({ ok -> busy = false; if (ok) { createFor = null; adding = false; showTasks = false } }) {
                        if (taskId != null) createOutcome(taskId, title, step, condition) else addMilestone(outcome!!, step, condition)
                    }
                }) { Text(if (busy) "Saving…" else "Save roadmap") } },
                dismissButton = { TextButton(enabled = !busy, onClick = { createFor = null; adding = false }) { Text("Cancel") } })
        }
    }
}
