package dev.toghrul.ember.ui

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
import java.time.LocalDate
import java.util.UUID

@Composable
fun RecallScreen(state: EmberState, open: (String) -> Unit) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    var taskFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val activeTasks = state.tasks.filter { !it.archived }.map { it.id }.toSet()
    val prompts = state.growth.prompts.filter { p ->
        val taskId = state.sessions.firstOrNull { it.id == p.sourceSessionId }?.taskId
        (taskFilter == null || taskId == taskFilter) && (showAll || (!p.archived && taskId in activeTasks && p.nextDate != null && p.nextDate <= state.today.toString()))
    }.sortedWith(compareBy<RecallPromptRecord> { it.nextDate ?: "9999-12-31" }.thenBy { it.id })
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { ScreenHeader("Recall", "Try first. Compare. Decide when to revisit.") }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!showAll, { showAll = false }, label = { Text("Ready to revisit") })
            FilterChip(showAll, { showAll = true }, label = { Text("Library") })
        } }
        item { Column {
            TextButton(onClick = { taskFilter = null }) { Text(if (taskFilter == null) "All tasks ✓" else "All tasks") }
            state.tasks.filter { t -> state.growth.prompts.any { p -> state.sessions.any { it.id == p.sourceSessionId && it.taskId == t.id } } }.forEach { t ->
                TextButton(onClick = { taskFilter = t.id }) { Text(t.name + if (taskFilter == t.id) " ✓" else "") }
            }
        } }
        if (prompts.isEmpty()) item { GrowthCard { Text(if (showAll) "No questions saved here yet." else "Nothing scheduled for today.", style = MaterialTheme.typography.titleLarge); Text("Create a question from a saved work record in Progress. Practice is optional.", color = EmberColors.Muted) } }
        if (!showAll && prompts.size > 5) item { Text("Showing five for a short review. The Library keeps every question available.", color = EmberColors.Muted) }
        items(if (showAll) prompts else prompts.take(5), key = { it.id }) { p ->
            GrowthCard(state.tasks.firstOrNull { t -> state.sessions.any { it.id == p.sourceSessionId && it.taskId == t.id } }?.name) {
                Text(p.question, style = MaterialTheme.typography.titleLarge)
                Text(if (p.archived) "Archived question" else p.nextDate?.let { "Review: $it" } ?: "No schedule", color = EmberColors.Muted)
                val last = state.growth.attempts.filter { it.promptId == p.id }.maxByOrNull { it.reviewedAtMs }
                if (last != null) Text("Last self-assessment: ${last.assessment.label()}", color = EmberColors.Gold)
                Button(onClick = { open(p.id) }) { Text(if (p.archived) "Open question" else "Try this question") }
            }
        }
    }
}

@Composable
fun RecallEditor(source: SessionRecord, existing: RecallPromptRecord?, state: EmberState, model: EmberViewModel,
    error: String?, back: () -> Unit, saved: (String) -> Unit) {
    val work = state.growth.work.firstOrNull { it.sessionId == source.id }
    val linked = state.sessions.firstOrNull { it.id == work?.sourceSessionId }
    FreshGrowthDraft("${source.id}|${source.taskId}|${source.title}|${source.note}|$existing") {
        var id by rememberSaveable { mutableStateOf(existing?.id ?: UUID.randomUUID().toString()) }
        var question by rememberSaveable { mutableStateOf(existing?.question.orEmpty()) }
        var reference by rememberSaveable { mutableStateOf(existing?.reference ?: source.note.ifBlank { linked?.note.orEmpty() }) }
        var date by rememberSaveable { mutableStateOf(existing?.nextDate.orEmpty()) }
        var busy by remember { mutableStateOf(false) }
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ScreenHeader(if (existing == null) "Create Recall question" else "Edit question", back = back)
            Text("Source: ${source.title.ifBlank { "Work session" }}", color = EmberColors.Muted)
            GrowthField(question, { question = it }, "Question", 500, 3, !busy)
            GrowthField(reference, { reference = it }, "Reference answer", 4000, 5, !busy)
            Text("This reference is your comparison text. Editing the Notebook later will not silently change it.", color = EmberColors.Muted)
            ReviewDateChoices(date, { date = it }, state.today, !busy)
            if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
            Button(enabled = !busy && question.isNotBlank() && reference.isNotBlank(), onClick = {
                busy = true
                model.growthAction({ ok -> busy = false; if (ok) saved(id) }) {
                    saveRecall(existing, RecallPromptRecord(id, source.id, question.trim(), reference.trim(), date.trim().ifBlank { null }, existing?.archived ?: false, UUID.randomUUID().toString()))
                }
            }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Saving…" else "Save question") }
        }
    }
}

@Composable
private fun ReviewDateChoices(date: String, change: (String) -> Unit, today: LocalDate, enabled: Boolean) {
    Text("Next review · your choice", style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(1L to "Tomorrow", 3L to "3 days", 7L to "7 days").forEach { (days, label) ->
            TextButton(enabled = enabled, onClick = { change(today.plusDays(days).toString()) }) { Text(label) }
        }
    }
    GrowthField(date, change, "Review date YYYY-MM-DD (optional)", 10, enabled = enabled)
    TextButton(enabled = enabled, onClick = { change("") }) { Text("No schedule") }
}

@Composable
fun RecallPractice(prompt: RecallPromptRecord, state: EmberState, model: EmberViewModel, error: String?, back: () -> Unit,
    edit: () -> Unit, openSource: (String) -> Unit) {
    val source = state.sessions.firstOrNull { it.id == prompt.sourceSessionId }
    val task = state.tasks.firstOrNull { it.id == source?.taskId }
    val readOnly = prompt.archived || task?.archived != false
    FreshGrowthDraft("$prompt|$readOnly") {
        var answer by rememberSaveable { mutableStateOf("") }
        var mental by rememberSaveable { mutableStateOf(false) }
        var revealed by rememberSaveable { mutableStateOf(false) }
        var assessment by rememberSaveable { mutableStateOf<RecallAssessment?>(null) }
        var date by rememberSaveable { mutableStateOf("") }
        var operation by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
        var busy by remember { mutableStateOf(false) }
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ScreenHeader("Recall practice", back = back)
            Text(task?.name.orEmpty(), color = EmberColors.Gold)
            Text(prompt.question, style = MaterialTheme.typography.headlineMedium)
            if (!readOnly) {
                if (!revealed) {
                    GrowthField(answer, { answer = it }, "Your answer", 4000, 4)
                    Button(enabled = answer.isNotBlank(), onClick = { revealed = true; mental = false }, modifier = Modifier.fillMaxWidth()) { Text("Reveal reference") }
                    TextButton(onClick = { answer = ""; mental = true; revealed = true }) { Text("I tried mentally — reveal") }
                } else {
                    if (!mental) GrowthCard("Your attempt") { Text(answer) }
                    GrowthCard("Reference answer") { Text(prompt.reference) }
                    Text("Self-assessment", style = MaterialTheme.typography.titleMedium)
                    RecallAssessment.entries.forEach { option -> FilterChip(assessment == option, { assessment = option }, enabled = !busy, label = { Text(option.label()) }) }
                    ReviewDateChoices(date, { date = it }, state.today, !busy)
                    if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
                    Button(enabled = !busy && assessment != null, modifier = Modifier.fillMaxWidth(), onClick = {
                        busy = true
                        model.growthAction({ ok -> busy = false; if (ok) back() }) {
                            recordRecall(prompt, operation, answer, mental, assessment!!, date.trim().ifBlank { null })
                        }
                    }) { Text(if (busy) "Saving…" else "Save review") }
                }
            } else { Text("Archived · previous attempts remain available", color = EmberColors.Muted); GrowthCard("Reference answer") { Text(prompt.reference) } }
            // Source/history can reveal the answer, so gate them during a new attempt too.
            if (revealed || readOnly) {
                TextButton(onClick = { openSource(prompt.sourceSessionId) }) { Text("Open source work") }
                SectionTitle("Previous attempts")
                state.growth.attempts.filter { it.promptId == prompt.id }.sortedByDescending { it.reviewedAtMs }.forEach { a ->
                    GrowthCard(a.assessment.label()) {
                        Text(java.time.Instant.ofEpochMilli(a.reviewedAtMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString(), color = EmberColors.Muted)
                        Text(a.question)
                        Text(if (a.mental) "Mental attempt · no written answer" else a.answer)
                        Text("Reference used: ${a.reference}", color = EmberColors.Muted)
                    }
                }
            }
            if (task?.archived == false) {
                TextButton(onClick = edit) { Text("Edit question / schedule") }
                TextButton(enabled = !busy, onClick = { busy = true; model.growthAction({ ok -> busy = false; if (ok) back() }) { saveRecall(prompt, prompt.copy(archived = !prompt.archived)) } }) { Text(if (prompt.archived) "Unarchive question" else "Archive question") }
            }
        }
    }
}
