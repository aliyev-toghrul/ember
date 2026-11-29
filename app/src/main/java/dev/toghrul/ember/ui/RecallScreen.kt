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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecallScreen(state: EmberState, open: (String) -> Unit) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    var taskFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val activeTasks = state.tasks.filter { !it.archived }.map { it.id }.toSet()
    val prompts = state.growth.prompts.filter { p ->
        val taskId = state.sessions.firstOrNull { it.id == p.sourceSessionId }?.taskId
        (taskFilter == null || taskId == taskFilter) && (showAll || (!p.archived && taskId in activeTasks && p.nextDate != null && p.nextDate <= state.today.toString()))
    }.sortedWith(compareBy<RecallPromptRecord> { it.nextDate ?: "9999-12-31" }.thenBy { it.id })
    val filterTasks = state.tasks.filter { t -> state.growth.prompts.any { p -> state.sessions.any { it.id == p.sourceSessionId && it.taskId == t.id } } }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenHeader("Recall", "Try first. Compare. Decide when to revisit.") }
        item {
            PillToggle(
                options = listOf(false, true),
                selected = showAll,
                label = { if (it) "Library" else "Ready to revisit" },
                onSelect = { showAll = it },
            )
        }
        if (filterTasks.isNotEmpty()) item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = taskFilter == null, onClick = { taskFilter = null }, label = { Text("All tasks") })
                filterTasks.forEach { t ->
                    FilterChip(selected = taskFilter == t.id, onClick = { taskFilter = t.id }, label = { Text(t.name) })
                }
            }
        }
        if (prompts.isEmpty()) item {
            GlowCard(Hue.Recall, Modifier.fillMaxWidth(), title = "Recall queue", icon = Lucide.Brain, strength = 0.75f) {
                Text(if (showAll) "No questions saved here yet" else "Nothing scheduled for today", style = MaterialTheme.typography.titleLarge)
                Text("Create a question from a saved work record in Progress. Practice is optional.", color = EmberColors.Secondary)
            }
        }
        if (!showAll && prompts.size > 5) item { Meta("Showing five for a short review. The Library keeps every question available.") }
        items(if (showAll) prompts else prompts.take(5), key = { it.id }) { p ->
            val taskName = state.tasks.firstOrNull { t -> state.sessions.any { it.id == p.sourceSessionId && it.taskId == t.id } }?.name
            GlowCard(Hue.Recall, Modifier.fillMaxWidth(), title = taskName ?: "Recall", icon = Lucide.Brain, strength = 0.75f) {
                Text(p.question, style = MaterialTheme.typography.titleLarge)
                Meta(if (p.archived) "Archived question" else p.nextDate?.let { "Review: $it" } ?: "No schedule")
                val last = state.growth.attempts.filter { it.promptId == p.id }.maxByOrNull { it.reviewedAtMs }
                if (last != null) Meta("Last self-assessment: ${last.assessment.label()}", color = EmberColors.Gold)
                PillButton(if (p.archived) "Open question" else "Try this question", { open(p.id) }, icon = Lucide.Play, filled = true)
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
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
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ScreenHeader(if (existing == null) "Create Recall question" else "Edit question", "Source: ${source.title.ifBlank { "Work session" }}", back = back)
            PlainCard(Modifier.fillMaxWidth()) {
                GrowthField(question, { question = it }, "Question", 500, 3, !busy)
                GrowthField(reference, { reference = it }, "Reference answer", 4000, 5, !busy)
                Meta("This reference is your comparison text. Editing the Notebook later will not silently change it.")
            }
            PlainCard(Modifier.fillMaxWidth()) {
                ReviewDateChoices(date, { date = it }, state.today, !busy)
            }
            if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
            PillButton(
                label = if (busy) "Saving…" else "Save question",
                onClick = {
                    busy = true
                    model.growthAction({ ok -> busy = false; if (ok) saved(id) }) {
                        saveRecall(existing, RecallPromptRecord(id, source.id, question.trim(), reference.trim(), date.trim().ifBlank { null }, existing?.archived ?: false, UUID.randomUUID().toString()))
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                icon = Lucide.Check,
                filled = true,
                enabled = !busy && question.isNotBlank() && reference.isNotBlank(),
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewDateChoices(date: String, change: (String) -> Unit, today: LocalDate, enabled: Boolean) {
    Text("Next review · your choice", style = MaterialTheme.typography.titleSmall, color = EmberColors.Secondary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(1L to "Tomorrow", 3L to "3 days", 7L to "7 days").forEach { (days, label) ->
            val target = today.plusDays(days).toString()
            FilterChip(selected = date == target, enabled = enabled, onClick = { change(target) }, label = { Text(label) })
        }
        FilterChip(selected = date.isBlank(), enabled = enabled, onClick = { change("") }, label = { Text("No schedule") })
    }
    GrowthField(date, change, "Review date YYYY-MM-DD (optional)", 10, enabled = enabled)
}

@OptIn(ExperimentalLayoutApi::class)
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
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ScreenHeader("Recall practice", task?.name, back = back)
            GlowCard(Hue.Recall, Modifier.fillMaxWidth(), title = task?.name ?: "Question", icon = Lucide.Brain, strength = 0.8f) {
                Text(prompt.question, style = MaterialTheme.typography.headlineSmall)
            }
            if (!readOnly) {
                if (!revealed) {
                    PlainCard(Modifier.fillMaxWidth()) {
                        GrowthField(answer, { answer = it }, "Your answer", 4000, 4)
                        PillButton("Reveal reference", { revealed = true; mental = false }, Modifier.fillMaxWidth(), icon = Lucide.Eye, filled = true, enabled = answer.isNotBlank())
                        PillButton("I tried mentally — reveal", { answer = ""; mental = true; revealed = true }, Modifier.fillMaxWidth(), icon = Lucide.Eye)
                    }
                } else {
                    if (!mental) PlainCard(Modifier.fillMaxWidth()) {
                        Meta("Your attempt")
                        Text(answer)
                    }
                    GlowCard(Hue.Recall, Modifier.fillMaxWidth(), title = "Reference answer", icon = Lucide.Brain, strength = 0.7f) {
                        Text(prompt.reference)
                    }
                    PlainCard(Modifier.fillMaxWidth()) {
                        Text("Self-assessment", style = MaterialTheme.typography.titleSmall, color = EmberColors.Secondary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            RecallAssessment.entries.forEach { option -> FilterChip(assessment == option, { assessment = option }, enabled = !busy, label = { Text(option.label()) }) }
                        }
                        ReviewDateChoices(date, { date = it }, state.today, !busy)
                    }
                    if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
                    PillButton(
                        label = if (busy) "Saving…" else "Save review",
                        onClick = {
                            busy = true
                            model.growthAction({ ok -> busy = false; if (ok) back() }) {
                                recordRecall(prompt, operation, answer, mental, assessment!!, date.trim().ifBlank { null })
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        icon = Lucide.Check,
                        filled = true,
                        enabled = !busy && assessment != null,
                    )
                }
            } else {
                Meta("Archived · previous attempts remain available")
                PlainCard(Modifier.fillMaxWidth()) {
                    Meta("Reference answer")
                    Text(prompt.reference)
                }
            }
            // Source/history can reveal the answer, so gate them during a new attempt too.
            if (revealed || readOnly) {
                PillButton("Open source work", { openSource(prompt.sourceSessionId) }, Modifier.fillMaxWidth(), icon = Lucide.Link)
                val attempts = state.growth.attempts.filter { it.promptId == prompt.id }.sortedByDescending { it.reviewedAtMs }
                if (attempts.isNotEmpty()) {
                    SectionTitle("Previous attempts", "${attempts.size}")
                    attempts.forEach { a ->
                        PlainCard(Modifier.fillMaxWidth()) {
                            Meta("${a.assessment.label()} · ${java.time.Instant.ofEpochMilli(a.reviewedAtMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate()}")
                            Text(a.question, style = MaterialTheme.typography.titleSmall)
                            Text(if (a.mental) "Mental attempt · no written answer" else a.answer, color = EmberColors.Secondary)
                            Meta("Reference used: ${a.reference}")
                        }
                    }
                }
            }
            if (task?.archived == false) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Edit question / schedule", edit, Modifier.weight(1f), icon = Lucide.Pencil)
                    PillButton(
                        label = if (prompt.archived) "Unarchive question" else "Archive question",
                        onClick = { busy = true; model.growthAction({ ok -> busy = false; if (ok) back() }) { saveRecall(prompt, prompt.copy(archived = !prompt.archived)) } },
                        modifier = Modifier.weight(1f),
                        icon = Lucide.Archive,
                        enabled = !busy,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
