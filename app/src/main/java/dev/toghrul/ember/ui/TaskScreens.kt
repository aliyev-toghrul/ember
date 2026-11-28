package dev.toghrul.ember.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.toghrul.ember.data.EmberState
import dev.toghrul.ember.domain.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun TaskDetail(task: TaskRecord, state: EmberState, back: () -> Unit, edit: () -> Unit,
               complete: (Boolean) -> Unit, saveNote: (String) -> Unit, archive: () -> Unit,
               startFocus: (() -> Unit)? = null, notebook: (() -> Unit)? = null,
               focusControls: (@Composable () -> Unit)? = null,
               nextStepControls: (@Composable () -> Unit)? = null) {
    val history = state.completions.filter { it.taskId == task.id }
    val stats = statistics(task, history, state.today)
    val todayEntry = history.firstOrNull { it.date == state.today.toString() }
    val noteDate = state.today.toString()
    // Saveable inputs alone do not validate a draft restored after leaving this screen.
    var note by rememberSaveable(task.id, noteDate, stateSaver = Saver<String, Any>(
        save = { listOf(task.id, noteDate, it) },
        restore = { saved ->
            val values = saved as? List<*>
            if (values?.size == 3 && values[0] == task.id && values[1] == noteDate)
                values[2] as? String ?: todayEntry?.note.orEmpty()
            else todayEntry?.note.orEmpty()
        },
    )) { mutableStateOf(todayEntry?.note.orEmpty()) }
    var confirmArchive by remember { mutableStateOf(false) }
    val accent = EmberColors.accent(task.accent)
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp)) {
        ScreenHeader("Task details", back = back, trailing = {
            IconButton(onClick = edit) { Icon(Icons.Default.Edit, "Edit task") }
        })
        Row(verticalAlignment = Alignment.CenterVertically) {
            TaskSymbol(task.icon, accent, Modifier.padding(end = 12.dp))
            Text(state.categories.firstOrNull { it.id == task.categoryId }?.name ?: "Uncategorized",
                color = EmberColors.Muted, style = MaterialTheme.typography.bodyMedium)
        }
        Text(task.name, Modifier.padding(top = 20.dp, bottom = 8.dp), style = MaterialTheme.typography.headlineLarge)
        val priorityLabel = TaskPriority.fromValue(task.priority).name.lowercase().replaceFirstChar { it.uppercase() }
        val sourceLabel = if (task.sourceProvider == TaskSourceProvider.GOOGLE_TASKS) "Google Tasks" else "Local"
        Text(
            buildString {
                append("Created ${displayDate(Instant.ofEpochMilli(task.createdAt).atZone(ZoneId.systemDefault()).toLocalDate())}")
                append(" · $sourceLabel · $priorityLabel priority")
                if (task.dueDate != null) append(" · Due ${task.dueDate}")
            },
            style = MaterialTheme.typography.labelSmall,
            color = EmberColors.Muted,
        )
        if (task.description.isNotEmpty()) Text(task.description, Modifier.padding(top = 20.dp), style = MaterialTheme.typography.bodyLarge)
        Row(Modifier.fillMaxWidth().padding(vertical = 28.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stats.current.toString().padStart(2, '0'), fontSize = 72.sp, fontWeight = FontWeight.SemiBold,
                letterSpacing = (-4).sp, color = accent)
            Column(Modifier.padding(start = 16.dp).weight(1f)) {
                Text("day streak", style = MaterialTheme.typography.titleMedium)
                Text(when { task.archived -> "Task archived"; stats.completedToday -> "Today's work is in the books.";
                    stats.current > 0 -> "Keep the chain going today."; else -> "One check-in starts the fire." },
                    color = EmberColors.Muted, style = MaterialTheme.typography.bodyMedium)
            }
            if (androidx.compose.ui.platform.LocalDensity.current.fontScale < 1.4f) Flame(Modifier.size(64.dp))
        }
        Row(Modifier.fillMaxWidth().background(EmberColors.Surface, RoundedCornerShape(20.dp)).padding(20.dp)) {
            StatValue(stats.best, "Best streak", Modifier.weight(1f))
            StatValue(stats.total, "Total days", Modifier.weight(1f))
        }
        nextStepControls?.invoke()
        if (!task.archived) {
            if(startFocus != null) Button(onClick = startFocus, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Start focus session") }
            focusControls?.invoke()
        }
        if(notebook != null) OutlinedButton(onClick = notebook, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Notebook & activity") }
        if (!task.archived) {
            Button(onClick = { complete(!stats.completedToday) }, Modifier.fillMaxWidth().padding(top = 20.dp).heightIn(min = 52.dp)) {
                if (stats.completedToday) { Icon(Icons.Default.Check, null); Spacer(Modifier.width(8.dp)) }
                Text(if (stats.completedToday) "Undo today's completion" else "Complete today")
            }
        }
        SectionTitle("Your consistency", "12 weeks")
        ActivityHeatmap(history.map { LocalDate.parse(it.date) }.toSet(), state.today)
        if (!task.archived) {
            SectionTitle("Today's note")
            OutlinedTextField(note, { if (it.length <= 2000) note = it }, label = { Text("What did you work on?") },
                modifier = Modifier.fillMaxWidth(), minLines = 3, enabled = stats.completedToday,
                supportingText = { Text(if (stats.completedToday) "${note.length} / 2,000" else "Complete today to add a note.") })
            OutlinedButton(onClick = { note = note.trim(); saveNote(note) }, enabled = stats.completedToday && note != todayEntry?.note,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Save note") }
            TextButton(onClick = { confirmArchive = true }, modifier = Modifier.fillMaxWidth().padding(top = 24.dp)) { Text("Archive task", color = EmberColors.Muted) }
        }
        Spacer(Modifier.height(24.dp))
    }
    if (confirmArchive) AlertDialog(onDismissRequest = { confirmArchive = false }, title = { Text("Archive this task?") },
        text = { Text("Any active session for this task will be cancelled. Saved notes and history stay. You can restore the task from Settings.") },
        confirmButton = { TextButton(onClick = { confirmArchive = false; archive() }) { Text("Archive") } },
        dismissButton = { TextButton(onClick = { confirmArchive = false }) { Text("Cancel") } })
}

@Composable
fun TaskEditor(existing: TaskRecord?, categories: List<CategoryRecord>, errorMessage: String?, back: () -> Unit,
               addCategory: (String, (String) -> Unit) -> Unit,
               save: (String, String, String?, Int, Int, Int, String?) -> Unit) {
    val key = existing?.id ?: "new"
    var name by rememberSaveable(key) { mutableStateOf(existing?.name.orEmpty()) }
    var description by rememberSaveable(key) { mutableStateOf(existing?.description.orEmpty()) }
    var categoryId by rememberSaveable(key) { mutableStateOf(existing?.categoryId) }
    var icon by rememberSaveable(key) { mutableIntStateOf(existing?.icon ?: 0) }
    var accent by rememberSaveable(key) { mutableIntStateOf(existing?.accent ?: 0) }
    var priority by rememberSaveable(key) { mutableIntStateOf(existing?.priority ?: TaskPriority.MEDIUM.value) }
    var dueDate by rememberSaveable(key) { mutableStateOf(existing?.dueDate.orEmpty()) }
    var showCategory by rememberSaveable { mutableStateOf(false) }
    var categoryName by rememberSaveable { mutableStateOf("") }
    var categoryError by remember { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var categorySaving by remember { mutableStateOf(false) }
    LaunchedEffect(errorMessage) { if (errorMessage != null) { saving = false; categorySaving = false } }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp)) {
        ScreenHeader(if (existing == null) "A new commitment" else "Edit your task", back = back)
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            TaskSymbol(icon, EmberColors.accent(accent))
            Text("Small steps. Lasting momentum.", Modifier.padding(start = 12.dp), color = EmberColors.Muted, style = MaterialTheme.typography.bodyMedium)
        }
        OutlinedTextField(name, { if (it.length <= 80) { name = it; error = null } }, label = { Text("Task name") },
            placeholder = { Text("Review ML with ChatGPT") }, modifier = Modifier.fillMaxWidth(), singleLine = true,
            isError = error != null, supportingText = { Text(error ?: "${name.length} / 80") })
        OutlinedTextField(description, { if (it.length <= 2000) description = it }, label = { Text("Description (optional)") },
            placeholder = { Text("What counts as a good day for this task?") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), minLines = 3,
            supportingText = { Text("${description.length} / 2,000") })
        SectionTitle("Priority")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(TaskPriority.entries) { p ->
                FilterChip(
                    selected = priority == p.value,
                    onClick = { priority = p.value },
                    label = { Text(p.name.lowercase().replaceFirstChar { it.uppercase() }) },
                )
            }
        }
        OutlinedTextField(
            value = dueDate,
            onValueChange = { if (it.length <= 10) dueDate = it },
            label = { Text("Due date (optional, YYYY-MM-DD)") },
            placeholder = { Text("2026-12-15") },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            singleLine = true,
            trailingIcon = {
                if (dueDate.isNotEmpty()) TextButton(onClick = { dueDate = "" }) { Text("Clear") }
            },
        )
        SectionTitle("Category")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(categoryId == null, { categoryId = null }, label = { Text("Uncategorized") }) }
            items(categories, key = { it.id }) { c -> FilterChip(categoryId == c.id, { categoryId = c.id }, label = { Text(c.name) }) }
        }
        TextButton(onClick = { showCategory = true }) { Text("+ Create category") }
        SectionTitle("Choose a symbol")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(taskSymbols.indices.toList()) { index ->
                FilterChip(icon == index, { icon = index }, label = { Text(taskSymbols[index], fontFamily = FontFamily.Monospace) })
            }
        }
        SectionTitle("Accent")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EmberColors.Accents.forEachIndexed { index, color ->
                FilledTonalIconButton(onClick = { accent = index }, colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = color.copy(alpha = 0.16f)),
                    modifier = Modifier.size(48.dp)) {
                    if (accent == index) Icon(Icons.Default.Check, "Accent ${index + 1}, selected", tint = color)
                    else Box(Modifier.size(20.dp).background(color, CircleShape).then(Modifier), contentAlignment = Alignment.Center) {
                        Text("${index + 1}", color = EmberColors.Background, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        Surface(color = EmberColors.Surface, shape = RoundedCornerShape(16.dp), modifier = Modifier.padding(vertical = 24.dp)) {
            Text("One completion per day. Miss a day and your current streak resets; your best stays saved.",
                Modifier.padding(16.dp), color = EmberColors.Muted, style = MaterialTheme.typography.bodyMedium)
        }
        Button(onClick = {
            if (name.trim().isEmpty()) error = "Give your task a name."
            else { saving = true; save(name, description, categoryId, icon, accent, priority, dueDate.trim().takeIf { it.isNotEmpty() }) }
        }, enabled = !saving, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(if (saving) "Saving…" else if (existing == null) "Create task" else "Save changes")
        }
        Spacer(Modifier.height(24.dp))
    }
    if (showCategory) AlertDialog(onDismissRequest = { if (!categorySaving) showCategory = false },
        title = { Text("Create category") }, text = {
            OutlinedTextField(categoryName, { if (it.length <= 40) { categoryName = it; categoryError = null } }, label = { Text("Category name") },
                placeholder = { Text("Machine learning") }, singleLine = true, isError = categoryError != null,
                supportingText = { Text(categoryError ?: "${categoryName.length} / 40") })
        }, confirmButton = {
            TextButton(enabled = categoryName.isNotBlank() && !categorySaving, onClick = {
                if (categories.any { it.name.equals(categoryName.trim(), ignoreCase = true) }) categoryError = "That category already exists."
                else {
                    categorySaving = true
                    addCategory(categoryName) { id -> categoryId = id; showCategory = false; categoryName = ""; categorySaving = false }
                }
            }) { Text(if (categorySaving) "Creating…" else "Create") }
        }, dismissButton = { TextButton(enabled = !categorySaving, onClick = { showCategory = false }) { Text("Cancel") } })
}
