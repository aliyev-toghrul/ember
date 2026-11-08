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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.data.*
import dev.toghrul.ember.domain.*

@Composable
fun PrepareFocus(task: TaskRecord, state: EmberState, back: () -> Unit, start: (String, String, String?) -> Unit) {
    val outcome = state.growth.outcomes.firstOrNull { it.taskId == task.id && it.activeSlot == 1 }
    val milestone = state.growth.milestones.firstOrNull { it.outcomeId == outcome?.id && it.currentSlot == 1 }
    val step = currentNextStep(task.id, state.nextSteps)
    FreshGrowthDraft("${task.id}|$step|$milestone") {
    var first by rememberSaveable(task.id, step?.id, milestone?.id) { mutableStateOf(step?.text.orEmpty()) }
    var expected by rememberSaveable(task.id, milestone?.id) { mutableStateOf(milestone?.finishCondition.orEmpty()) }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ScreenHeader("Before you start", back = back)
        Text(task.name, style = MaterialTheme.typography.headlineMedium)
        if (milestone != null) GrowthCard("Current milestone") { Text(milestone.title); Text(milestone.finishCondition, color = EmberColors.Muted) }
        GrowthField(first, { first = it }, "Concrete first step (optional)", 300, 2)
        GrowthField(expected, { expected = it }, "Expected result (optional)", 1000, 3)
        Text("These fields guide this session. Your task's saved next step stays unchanged until you update it.", color = EmberColors.Muted)
        Button(onClick = { start(first, expected, milestone?.id) }, modifier = Modifier.fillMaxWidth(), enabled = !task.archived) { Text("Start focus") }
    }
    }
}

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
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ScreenHeader("Save your work", back = ::leave)
            Text(task?.name.orEmpty(), style = MaterialTheme.typography.titleLarge)
            Text("Unfinished work belongs here too. Saving adds no check-in or milestone completion.", color = EmberColors.Muted)
            if (!original?.expectedResult.isNullOrBlank()) GrowthCard("Expected result") { Text(original!!.expectedResult) }
            GrowthField(title, { title = it }, "Topic title", 120, enabled = !busy)
            GrowthField(note, { note = it }, "What I did / learned", 2000, 3, !busy)
            GrowthField(blocker, { blocker = it }, "Where I got stuck (optional)", 2000, 2, !busy)
            GrowthField(nextText, { nextText = it }, "Next step for this task", 300, 2, !busy)
            TextButton(onClick = { details = !details }) { Text("Support & evidence (optional)") }
            if(details) {
            GrowthField(independent, { independent = it }, "What I could do myself (optional)", 2000, 2, !busy)
            Text("Support used · optional", style = MaterialTheme.typography.titleMedium)
            Assistance.entries.forEach { option ->
                FilterChip(selected = assistance == option, onClick = { assistance = option }, enabled = !busy, label = { Text(option.label()) })
            }
            Text("Help is part of learning. These labels are your description, not a score.", color = EmberColors.Muted)
            GrowthField(url, { url = it }, "Repo / result link (optional)", 2048, enabled = !busy)
            OutlinedButton(enabled = !busy, onClick = { picking = !picking }) { Text("Link an existing Notebook entry") }
            val linked = state.sessions.firstOrNull { it.id == source }
            if (linked != null) GrowthCard("Linked Notebook entry") {
                Text(linked.title.ifBlank { "Untitled note" }); Text(linked.note, color = EmberColors.Muted)
                TextButton(enabled = !busy, onClick = { source = null }) { Text("Remove link") }
            }
            if (picking) {
                val candidates = state.sessions.filter { it.taskId == session.taskId && it.id != session.id && it.kind == SessionKind.FOCUS && (it.title.isNotBlank() || it.note.isNotBlank()) }
                if (candidates.isEmpty()) Text("No other saved Notebook entries for this task.", color = EmberColors.Muted)
                candidates.forEach { entry -> TextButton(onClick = { source = entry.id; picking = false }) { Text(entry.title.ifBlank { entry.note.take(80) }) } }
            }
            }
            if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
            Button(enabled = !busy && task?.archived == false, modifier = Modifier.fillMaxWidth(), onClick = {
                busy = true
                val edited = (original ?: WorkRecord(session.id)).copy(blocker = blocker.trim(), independentWork = independent.trim(), assistance = assistance, artifactUrl = url.trim(), sourceSessionId = source)
                model.growthAction({ ok -> busy = false; if (ok) saved() }) { saveWork(session, original, edited, title, note, nextText, next) }
            }) { Text(if (busy) "Saving…" else "Save work and next step") }
            Spacer(Modifier.height(24.dp))
        }
        if (discard) AlertDialog(onDismissRequest = { discard = false }, title = { Text("Leave unsaved work?") },
            text = { Text("Your previously saved record stays unchanged.") },
            confirmButton = { TextButton(onClick = { discard = false; back() }) { Text("Discard draft") } },
            dismissButton = { TextButton(onClick = { discard = false }) { Text("Keep editing") } })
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ScreenHeader("Work record", back = back)
        Text(task?.name.orEmpty(), color = EmberColors.Gold)
        Text(session.title.ifBlank { "Work session" }, style = MaterialTheme.typography.headlineMedium)
        Text(if (session.activeSlot != null) "Session in progress · timer available in Focus" else "${session.status.name.lowercase().replaceFirstChar { it.uppercase() }} · ${((session.durationMs - session.remainingMs) / 60000)} minutes recorded", color = EmberColors.Muted)
        if (!work?.firstStep.isNullOrBlank()) GrowthCard("Starting point") { Text(work!!.firstStep); if (work.expectedResult.isNotBlank()) Text("Expected: ${work.expectedResult}") }
        if (session.note.isNotBlank()) GrowthCard("Notebook") { Text(session.note) }
        if (!work?.blocker.isNullOrBlank()) GrowthCard("Left unresolved") { Text(work!!.blocker) }
        if (!work?.independentWork.isNullOrBlank()) GrowthCard("What I could do myself") { Text(work!!.independentWork) }
        if (work != null) Text("Support: ${work.assistance.label()}", color = EmberColors.Gold)
        if (source != null) GrowthCard("Linked Notebook entry") { Text(source.title.ifBlank { "Untitled note" }); Text(source.note); TextButton(onClick = { openSource(source.id) }) { Text("Open source note") } }
        if (!work?.artifactUrl.isNullOrBlank()) TextButton(onClick = {
            try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(work!!.artifactUrl))) }
            catch (_: android.content.ActivityNotFoundException) { model.reportError("No app is available to open this link.") }
        }) { Text(work!!.artifactUrl) }
        if (milestone != null) GrowthCard("${if (milestone.completed) "Completed" else "Attached"} milestone") {
            Text(milestone.title); Text("Done means: ${milestone.finishCondition}")
            if (task?.archived == false && outcome?.activeSlot == 1) OutlinedButton(enabled = !busy, onClick = {
                busy = true; model.growthAction({ busy = false }) { changeMilestone(milestone, completed = !milestone.completed) }
            }) { Text(if (milestone.completed) "Reopen milestone" else "Mark milestone complete") }
        }
        if (task?.archived == false) {
            Button(onClick = edit, modifier = Modifier.fillMaxWidth()) { Text("Edit work / next step") }
            if (session.title.isNotBlank() || session.note.isNotBlank() || work?.savedAtMs != null) OutlinedButton(onClick = recall, modifier = Modifier.fillMaxWidth()) { Text("Create Recall question") }
        }
        Text("Work records, milestone completion and daily check-ins are separate.", color = EmberColors.Muted)
        Spacer(Modifier.height(20.dp))
    }
}
