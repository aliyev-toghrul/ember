package dev.toghrul.ember.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import dev.toghrul.ember.data.*
import dev.toghrul.ember.domain.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrepareFocus(task: TaskRecord, state: EmberState, back: () -> Unit, start: (SessionCommand) -> Unit) {
    val outcome = state.growth.outcomes.firstOrNull { it.taskId == task.id && it.activeSlot == 1 }
    val milestone = state.growth.milestones.firstOrNull { it.outcomeId == outcome?.id && it.currentSlot == 1 }
    val step = currentNextStep(task.id, state.nextSteps)
    val preferred = state.preferences.firstOrNull { it.taskId == task.id }?.focusMinutes ?: DEFAULT_FOCUS_MINUTES
    FreshGrowthDraft("${task.id}|$step|$milestone") {
    var first by rememberSaveable(task.id, step?.id, milestone?.id) { mutableStateOf(step?.text.orEmpty()) }
    var expected by rememberSaveable(task.id, milestone?.id) { mutableStateOf(milestone?.finishCondition.orEmpty()) }
    var mode by rememberSaveable(task.id) { mutableStateOf(TimingMode.COUNTDOWN) }
    var minutes by rememberSaveable(task.id, preferred) { mutableStateOf(preferred.toString()) }
    var expectedMinutes by rememberSaveable(task.id) { mutableStateOf("") }
    var energy by rememberSaveable(task.id) { mutableStateOf<Int?>(null) }
    var goal by rememberSaveable(task.id) { mutableStateOf<HybridGoalTag?>(null) }
    var startedAt by rememberSaveable(task.id) { mutableStateOf("") }
    var difficulty by rememberSaveable(task.id) { mutableStateOf<Int?>(null) }
    var focus by rememberSaveable(task.id) { mutableStateOf<Int?>(null) }
    var endingEnergy by rememberSaveable(task.id) { mutableStateOf<Int?>(null) }
    var result by rememberSaveable(task.id) { mutableStateOf<SessionOutcome?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val manual = mode == TimingMode.MANUAL_LOG
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenHeader(if (manual) "Log past work" else "Before you start", task.name, back = back)
        GlowCard(Hue.Focus, Modifier.fillMaxWidth(), title = "Timing mode", icon = Lucide.Timer, strength = 0.75f) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(TimingMode.COUNTDOWN to "Countdown", TimingMode.OPEN_STOPWATCH to "Stopwatch", TimingMode.MANUAL_LOG to "Log past work").forEach { (value, name) ->
                    FilterChip(selected = mode == value, onClick = { mode = value; error = null }, label = { Text(name) })
                }
            }
            if (mode != TimingMode.OPEN_STOPWATCH) {
                MinutesField(minutes, { minutes = it; error = null }, if (manual) "Minutes worked" else "Duration in minutes")
                if (!manual) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15, 25, 50, 90).forEach { preset -> FilterChip(selected = minutes == preset.toString(), onClick = { minutes = preset.toString() }, label = { Text("$preset min") }) }
                }
            }
        }
        if (manual) {
            PlainCard(Modifier.fillMaxWidth()) {
                OutlinedTextField(startedAt, { if (it.length <= 16) { startedAt = it; error = null } }, label = { Text("Started · yyyy-MM-dd HH:mm") }, singleLine = true,
                    supportingText = { Text("Leave empty if you have just finished.") }, modifier = Modifier.fillMaxWidth())
                CheckInEditor(CheckInValues(difficulty = difficulty, focus = focus, startingEnergy = energy, endingEnergy = endingEnergy, outcome = result, goal = goal),
                    { difficulty = it.difficulty; focus = it.focus; energy = it.startingEnergy; endingEnergy = it.endingEnergy; result = it.outcome; goal = it.goal })
            }
        } else {
            if (milestone != null) GlowCard(Hue.Practice, Modifier.fillMaxWidth(), title = "Current milestone", icon = Lucide.Target, strength = 0.7f) {
                Text(milestone.title, style = MaterialTheme.typography.titleMedium)
                Text(milestone.finishCondition, color = EmberColors.Secondary)
            }
            PlainCard(Modifier.fillMaxWidth()) {
                GrowthField(first, { first = it }, "Concrete first step (optional)", 300, 2)
                GrowthField(expected, { expected = it }, "Expected result (optional)", 1000, 3)
                if (mode == TimingMode.OPEN_STOPWATCH) MinutesField(expectedMinutes, { expectedMinutes = it; error = null }, "Expected minutes (optional)")
                TickRulerStepper("Starting energy (1–5)", energy, 1..5, { energy = it })
                OptionalChoice("Goal", HybridGoalTag.entries, goal, { goal = it })
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        PillButton(
            label = if (manual) "Save log" else "Start focus",
            onClick = {
                try {
                    val length = if (mode == TimingMode.OPEN_STOPWATCH) 0 else requireNotNull(minutes.toIntOrNull()) { "Enter a duration in minutes." }.also(::validateFocusMinutes)
                    start(if (manual) SessionCommand.LogManual(task.id, parseStart(startedAt, length), length,
                        CheckInValues(difficulty = difficulty, focus = focus, startingEnergy = energy, endingEnergy = endingEnergy, outcome = result, goal = goal))
                    else SessionCommand.Start(task.id, length, milestone?.id, first, expected, mode, energy,
                        expectedMinutes.takeIf { mode == TimingMode.OPEN_STOPWATCH && it.isNotEmpty() }?.toInt()?.also(::validateFocusMinutes), goal))
                } catch (e: IllegalArgumentException) { error = e.message }
            },
            modifier = Modifier.fillMaxWidth(),
            icon = if (manual) Lucide.Check else Lucide.Play,
            filled = true,
            enabled = !task.archived,
        )
        Spacer(Modifier.height(16.dp))
    }
    }
}

@Composable
private fun MinutesField(value: String, change: (String) -> Unit, label: String) {
    OutlinedTextField(value, { if (it.length <= 4 && it.all(Char::isDigit)) change(it) }, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
}

/** Empty means the work ended just now. */
private fun parseStart(text: String, minutes: Int): Long {
    if (text.isBlank()) return System.currentTimeMillis() - minutes * 60_000L
    return try {
        LocalDateTime.parse(text.trim(), DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(ResolverStyle.STRICT))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    } catch (_: java.time.DateTimeException) { throw IllegalArgumentException("Use yyyy-MM-dd HH:mm, for example 2026-11-28 14:30.") }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkEditor(session: SessionRecord, state: EmberState, model: EmberViewModel, error: String?, back: () -> Unit, saved: () -> Unit) {
    val original = state.growth.work.firstOrNull { it.sessionId == session.id }
    val next = currentNextStep(session.taskId, state.nextSteps)
    val task = state.tasks.firstOrNull { it.id == session.taskId }
    FreshGrowthDraft("${session.id}|${session.taskId}|${session.startedAtMs}|$original|${session.title}|${session.note}|$next|${task?.archived}") {
        var title by rememberSaveable { mutableStateOf(session.title) }
        var note by rememberSaveable { mutableStateOf(session.note) }
        var blocker by rememberSaveable { mutableStateOf(original?.blocker.orEmpty()) }
        var independent by rememberSaveable { mutableStateOf(original?.independentWork.orEmpty()) }
        var assistance by rememberSaveable { mutableStateOf(original?.assistance ?: Assistance.NOT_RECORDED) }
        var url by rememberSaveable { mutableStateOf(original?.artifactUrl.orEmpty()) }
        var source by rememberSaveable { mutableStateOf(original?.sourceSessionId) }
        var nextText by rememberSaveable { mutableStateOf(next?.text.orEmpty()) }
        var details by rememberSaveable { mutableStateOf(false) }
        var picking by rememberSaveable { mutableStateOf(false) }
        var busy by remember { mutableStateOf(false) }
        var discard by remember { mutableStateOf(false) }
        val dirty = title != session.title || note != session.note || blocker != original?.blocker.orEmpty() || independent != original?.independentWork.orEmpty() || assistance != (original?.assistance ?: Assistance.NOT_RECORDED) || url != original?.artifactUrl.orEmpty() || source != original?.sourceSessionId || nextText != next?.text.orEmpty()
        fun leave() { if (!busy) { if (dirty) discard = true else back() } }
        BackHandler { leave() }
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ScreenHeader("Save your work", task?.name, back = ::leave)
            Meta("Unfinished work belongs here too. Saving adds no check-in or milestone completion.")
            if (!original?.expectedResult.isNullOrBlank()) PlainCard(Modifier.fillMaxWidth()) {
                Meta("Expected result")
                Text(original!!.expectedResult)
            }
            PlainCard(Modifier.fillMaxWidth()) {
                GrowthField(title, { title = it }, "Topic title", 120, enabled = !busy)
                GrowthField(note, { note = it }, "What I did / learned", 2000, 3, !busy)
                GrowthField(blocker, { blocker = it }, "Where I got stuck (optional)", 2000, 2, !busy)
                GrowthField(nextText, { nextText = it }, "Next step for this task", 300, 2, !busy)
            }
            PillButton("Support & evidence (optional)", { details = !details }, Modifier.fillMaxWidth(), icon = Lucide.SlidersHorizontal)
            if (details) PlainCard(Modifier.fillMaxWidth()) {
                GrowthField(independent, { independent = it }, "What I could do myself (optional)", 2000, 2, !busy)
                Text("Support used · optional", style = MaterialTheme.typography.titleSmall, color = EmberColors.Secondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Assistance.entries.forEach { option ->
                        FilterChip(selected = assistance == option, onClick = { assistance = option }, enabled = !busy, label = { Text(option.label()) })
                    }
                }
                Meta("Help is part of learning. These labels are your description, not a score.")
                GrowthField(url, { url = it }, "Repo / result link (optional)", 2048, enabled = !busy)
                PillButton("Link an existing Notebook entry", { picking = !picking }, Modifier.fillMaxWidth(), icon = Lucide.Link, enabled = !busy)
                val linked = state.sessions.firstOrNull { it.id == source }
                if (linked != null) PlainCard(Modifier.fillMaxWidth()) {
                    Meta("Linked Notebook entry")
                    Text(linked.title.ifBlank { "Untitled note" }, style = MaterialTheme.typography.titleSmall)
                    Text(linked.note, color = EmberColors.Muted)
                    PillButton("Remove link", { source = null }, icon = Lucide.X, enabled = !busy)
                }
                if (picking) {
                    val candidates = state.sessions.filter { it.taskId == session.taskId && it.id != session.id && it.kind == SessionKind.FOCUS && (it.title.isNotBlank() || it.note.isNotBlank()) }
                    if (candidates.isEmpty()) Meta("No other saved Notebook entries for this task.")
                    candidates.forEach { entry ->
                        PlainCard(Modifier.fillMaxWidth(), onClick = { source = entry.id; picking = false }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Lucide.Link, null, Modifier.size(16.dp), tint = EmberColors.Secondary)
                                Text(entry.title.ifBlank { entry.note.take(80) }, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
            PillButton(
                label = if (busy) "Saving…" else "Save work and next step",
                onClick = {
                    busy = true
                    val edited = (original ?: WorkRecord(session.id)).copy(blocker = blocker.trim(), independentWork = independent.trim(), assistance = assistance, artifactUrl = url.trim(), sourceSessionId = source)
                    model.growthAction({ ok -> busy = false; if (ok) saved() }) { saveWork(session, original, edited, title, note, nextText, next) }
                },
                modifier = Modifier.fillMaxWidth(),
                icon = Lucide.Check,
                filled = true,
                enabled = !busy && task?.archived == false,
            )
            Spacer(Modifier.height(16.dp))
        }
        if (discard) AlertDialog(onDismissRequest = { discard = false }, title = { Text("Leave unsaved work?") },
            text = { Text("Your previously saved record stays unchanged.") },
            confirmButton = { PillButton("Discard draft", { discard = false; back() }, filled = true, destructive = true) },
            dismissButton = { PillButton("Keep editing", { discard = false }) })
    }
}

@Composable
fun WorkDetail(session: SessionRecord, state: EmberState, model: EmberViewModel, back: () -> Unit,
    edit: () -> Unit, recall: () -> Unit, openSource: (String) -> Unit) {
    val task = state.tasks.firstOrNull { it.id == session.taskId }
    val work = state.growth.work.firstOrNull { it.sessionId == session.id }
    val milestone = state.growth.milestones.firstOrNull { it.id == work?.milestoneId }
    val outcome = state.growth.outcomes.firstOrNull { it.id == milestone?.outcomeId }
    val source = state.sessions.firstOrNull { it.id == work?.sourceSessionId }
    val context = LocalContext.current
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenHeader("Work record", task?.name, back = back)
        GlowCard(Hue.Focus, Modifier.fillMaxWidth(), title = task?.name ?: "Session", icon = Lucide.Layers, strength = 0.75f) {
            Text(session.title.ifBlank { "Work session" }, style = MaterialTheme.typography.headlineSmall)
            Meta(if (session.activeSlot != null) "Session in progress · timer available in Focus" else "${session.status.name.lowercase().replaceFirstChar { it.uppercase() }} · ${(session.activeDurationMs ?: (session.durationMs - session.remainingMs)) / 60000} minutes recorded")
            if (work != null) Meta("Support: ${work.assistance.label()}", color = EmberColors.Gold)
        }
        if (session.kind == SessionKind.FOCUS && session.activeSlot == null) PlainCard(Modifier.fillMaxWidth()) {
            Meta("Check-in")
            Text(checkInSummary(session), style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"))
        }
        if (!work?.firstStep.isNullOrBlank()) PlainCard(Modifier.fillMaxWidth()) {
            Meta("Starting point")
            Text(work!!.firstStep)
            if (work.expectedResult.isNotBlank()) Text("Expected: ${work.expectedResult}", color = EmberColors.Secondary)
        }
        if (session.note.isNotBlank()) PlainCard(Modifier.fillMaxWidth()) {
            Meta("Notebook")
            Text(session.note)
        }
        if (!work?.blocker.isNullOrBlank()) PlainCard(Modifier.fillMaxWidth()) {
            Meta("Left unresolved", color = EmberColors.Gold)
            Text(work!!.blocker)
        }
        if (!work?.independentWork.isNullOrBlank()) PlainCard(Modifier.fillMaxWidth()) {
            Meta("What I could do myself")
            Text(work!!.independentWork)
        }
        if (source != null) PlainCard(Modifier.fillMaxWidth()) {
            Meta("Linked Notebook entry")
            Text(source.title.ifBlank { "Untitled note" }, style = MaterialTheme.typography.titleMedium)
            Text(source.note, color = EmberColors.Secondary)
            PillButton("Open source note", { openSource(source.id) }, icon = Lucide.Link)
        }
        if (!work?.artifactUrl.isNullOrBlank()) PillButton(work!!.artifactUrl, {
            try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(work.artifactUrl))) }
            catch (_: android.content.ActivityNotFoundException) { model.reportError("No app is available to open this link.") }
        }, Modifier.fillMaxWidth(), icon = Lucide.ExternalLink)
        if (milestone != null) GlowCard(Hue.Practice, Modifier.fillMaxWidth(), title = "${if (milestone.completed) "Completed" else "Attached"} milestone", icon = Lucide.Target, strength = 0.7f) {
            Text(milestone.title, style = MaterialTheme.typography.titleMedium)
            Text("Done means: ${milestone.finishCondition}", color = EmberColors.Secondary)
            if (task?.archived == false && outcome?.activeSlot == 1) PillButton(
                label = if (milestone.completed) "Reopen milestone" else "Mark milestone complete",
                onClick = { busy = true; model.growthAction({ busy = false }) { changeMilestone(milestone, completed = !milestone.completed) } },
                icon = if (milestone.completed) Lucide.RotateCcw else Lucide.Check,
                enabled = !busy,
            )
        }
        if (task?.archived == false) {
            PillButton("Edit work / next step", edit, Modifier.fillMaxWidth(), icon = Lucide.Pencil, filled = true)
            if (session.title.isNotBlank() || session.note.isNotBlank() || work?.savedAtMs != null) {
                PillButton("Create Recall question", recall, Modifier.fillMaxWidth(), icon = Lucide.Brain)
            }
        }
        Meta("Work records, milestone completion and daily check-ins are separate.")
        Spacer(Modifier.height(16.dp))
    }
}
