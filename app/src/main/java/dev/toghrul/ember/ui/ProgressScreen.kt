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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.data.*
import dev.toghrul.ember.domain.*

@OptIn(ExperimentalLayoutApi::class)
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
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ScreenHeader(
                title = if (outcome == null) "Progress" else "Your roadmap",
                subtitle = if (outcome == null) "Practice pool, roadmaps and work log" else task?.name,
                back = if (outcome == null) null else ({ selected = null }),
                trailing = {
                    if (outcome == null) {
                        if (calendar != null) RoundIcon(Lucide.Calendar, "Calendar and day insights", calendar)
                        RoundIcon(Lucide.Trophy, "Leaderboard", leaderboard)
                    }
                },
            )
        }
        if (outcome == null) {
            item { PracticePoolCard(state) }
            item { RecordedTimeCard(state) }
            if (state.growth.outcomes.isNotEmpty()) item { SectionTitle("Roadmaps", "${state.growth.outcomes.size}") }
            items(state.growth.outcomes, key = { it.id }) { o ->
                val owner = state.tasks.firstOrNull { it.id == o.taskId }
                val steps = state.growth.milestones.filter { it.outcomeId == o.id && !it.archived }
                GlowCard(Hue.Practice, Modifier.fillMaxWidth(), title = owner?.name ?: "Roadmap", icon = Lucide.Target, strength = 0.7f) {
                    Text(o.title, style = MaterialTheme.typography.titleLarge)
                    Meta("${steps.count { it.completed }} of ${steps.size} milestones completed")
                    if (o.completed || o.archived || owner?.archived == true) Meta(if (o.completed) "Completed roadmap" else "Archived", color = EmberColors.Gold)
                    PillButton("Open roadmap", { selected = o.id }, icon = Lucide.ChevronRight, filled = true)
                }
            }
            item {
                PillButton("Add a roadmap (optional)", { showTasks = !showTasks }, Modifier.fillMaxWidth(), icon = Lucide.Plus)
                if (showTasks) PlainCard(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Meta("Choose an existing task")
                    val eligible = state.tasks.filter { !it.archived && state.growth.outcomes.none { o -> o.taskId == it.id && o.activeSlot == 1 } }
                    eligible.forEach { t ->
                        PillButton(t.name, { createFor = t.id }, Modifier.fillMaxWidth(), icon = Lucide.Plus)
                    }
                    if (state.tasks.none { !it.archived }) Text("Create a task in Today first.", color = EmberColors.Muted)
                    else if (eligible.isEmpty()) Text("Every active task already has a roadmap.", color = EmberColors.Muted)
                }
            }
            item { SectionTitle("Recent work", "Recorded activity") }
            val recent = state.sessions.filter { it.kind == SessionKind.FOCUS && (it.title.isNotBlank() || it.note.isNotBlank() || state.growth.work.any { w -> w.sessionId == it.id && w.savedAtMs != null }) }.sortedByDescending { it.startedAtMs }.take(50)
            if (recent.isEmpty()) item { PlainCard(Modifier.fillMaxWidth()) { Text("Saved Notebook entries and work records will appear here. Start a focus session from Today.", color = EmberColors.Muted) } }
            items(recent, key = { "work:${it.id}" }) { s ->
                val w = state.growth.work.firstOrNull { it.sessionId == s.id }
                PlainCard(Modifier.fillMaxWidth(), onClick = { openWork(s.id) }) {
                    state.tasks.firstOrNull { it.id == s.taskId }?.name?.let { Meta(it) }
                    Text(s.title.ifBlank { "Work session" }, style = MaterialTheme.typography.titleMedium)
                    if (s.note.isNotBlank()) Text(s.note.take(200), color = EmberColors.Secondary)
                    if (w != null && w.assistance != Assistance.NOT_RECORDED) Meta(w.assistance.label(), color = EmberColors.Gold)
                    PillButton("Open work record", { openWork(s.id) }, icon = Lucide.ChevronRight)
                }
            }
            items(state.nextSteps.filter { it.completed }.take(20), key = { "step:${it.id}" }) { step ->
                PlainCard(Modifier.fillMaxWidth(), onClick = { openTask(step.taskId) }) {
                    Meta("Completed next step · ${state.tasks.firstOrNull { it.id == step.taskId }?.name.orEmpty()}")
                    Text(step.text)
                    PillButton("Open task", { openTask(step.taskId) }, icon = Lucide.ChevronRight)
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        } else {
            item {
                GlowCard(Hue.Practice, Modifier.fillMaxWidth(), title = task?.name ?: "Roadmap", icon = Lucide.Target, strength = 0.8f) {
                    Text(outcome.title, style = MaterialTheme.typography.headlineSmall)
                    Meta("${milestones.count { it.completed }} of ${milestones.size} milestones completed")
                    Meta("Completion records your decision, not a measurement of mastery.")
                }
            }
            items(milestones, key = { it.id }) { m ->
                val label = if (m.completed) "Completed" else if (m.currentSlot == 1) "Current milestone" else "${m.position + 1} · Next in roadmap"
                GlowCard(if (m.currentSlot == 1) Hue.Practice else Hue.Neutral, Modifier.fillMaxWidth(), title = label, icon = Lucide.Target, strength = if (m.currentSlot == 1) 0.75f else 0.5f) {
                    Text(m.title, style = MaterialTheme.typography.titleLarge)
                    Text("Done means: ${m.finishCondition}", color = EmberColors.Secondary)
                    val evidence = state.growth.work.filter { it.milestoneId == m.id && it.savedAtMs != null }
                    if (evidence.isEmpty()) Meta("No work attached yet")
                    else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        evidence.forEach { w ->
                            PillButton(state.sessions.firstOrNull { it.id == w.sessionId }?.title?.ifBlank { "Saved work" } ?: "Saved work",
                                { openWork(w.sessionId) }, icon = Lucide.Link)
                        }
                    }
                    if (editable) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!m.completed && m.currentSlot != 1) PillButton("Work on this next", { perform { changeMilestone(m, select = true) } }, icon = Lucide.Target, enabled = !busy)
                        if (m.currentSlot == 1) PillButton("Continue focus", { start(task!!.id) }, icon = Lucide.Play, filled = true)
                        PillButton(if (m.completed) "Reopen milestone" else "Mark milestone complete",
                            { perform { changeMilestone(m, completed = !m.completed) } },
                            icon = if (m.completed) Lucide.RotateCcw else Lucide.Check, enabled = !busy)
                    }
                }
            }
            if (editable) item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Add milestone", { adding = true }, Modifier.fillMaxWidth(), icon = Lucide.Plus)
                    if (milestones.isNotEmpty() && milestones.all { it.completed }) {
                        PillButton("Mark roadmap complete", { perform { changeOutcome(outcome, true) } }, Modifier.fillMaxWidth(), icon = Lucide.Check, filled = true, enabled = !busy)
                    }
                    PillButton("Archive roadmap", { perform { changeOutcome(outcome, false, archived = true) } }, Modifier.fillMaxWidth(), icon = Lucide.Archive, destructive = true, enabled = !busy)
                }
            }
            else if (task?.archived == false) item {
                PillButton("Reopen roadmap", { perform { changeOutcome(outcome, false) } }, Modifier.fillMaxWidth(), icon = Lucide.RotateCcw, enabled = !busy)
            }
            item { Spacer(Modifier.height(16.dp)) }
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
                confirmButton = { PillButton(if (busy) "Saving…" else "Save roadmap", {
                    busy = true
                    model.growthAction({ ok -> busy = false; if (ok) { createFor = null; adding = false; showTasks = false } }) {
                        if (taskId != null) createOutcome(taskId, title, step, condition) else addMilestone(outcome!!, step, condition)
                    }
                }, enabled = !busy && step.isNotBlank() && condition.isNotBlank() && (adding || title.isNotBlank()), filled = true) },
                dismissButton = { PillButton("Cancel", { createFor = null; adding = false }, enabled = !busy) })
        }
    }
}
