package dev.toghrul.ember.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenHeader("Task details", back = back, trailing = {
            RoundIcon(Lucide.Pencil, "Edit task", edit)
        })
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TaskSymbol(task.icon, accent)
            Column(Modifier.weight(1f)) {
                Text(task.name, style = MaterialTheme.typography.headlineSmall)
                val priorityLabel = TaskPriority.fromValue(task.priority).name.lowercase().replaceFirstChar { it.uppercase() }
                val sourceLabel = if (task.sourceProvider == TaskSourceProvider.GOOGLE_TASKS) "Google Tasks" else "Local"
                val category = state.categories.firstOrNull { it.id == task.categoryId }?.name ?: "Uncategorized"
                Meta(buildString {
                    append("$category · Created ${displayDate(Instant.ofEpochMilli(task.createdAt).atZone(ZoneId.systemDefault()).toLocalDate())}")
                    append(" · $sourceLabel · $priorityLabel priority")
                    if (task.dueDate != null) append(" · Due ${task.dueDate}")
                })
            }
        }
        if (task.description.isNotEmpty()) PlainCard(Modifier.fillMaxWidth()) {
            Text(task.description, style = MaterialTheme.typography.bodyLarge, color = EmberColors.Secondary)
        }
        GlowCard(Hue.Streak, Modifier.fillMaxWidth(), title = "Streak", icon = Lucide.Sprout, strength = 0.85f) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Figure(stats.current.toString().padStart(2, '0'), style = MaterialTheme.typography.displayLarge, color = accent)
                Column(Modifier.weight(1f)) {
                    Text("day streak", style = MaterialTheme.typography.titleMedium)
                    Text(when { task.archived -> "Task archived"; stats.completedToday -> "Today's work is in the books.";
                        stats.current > 0 -> "Keep the chain going today."; else -> "One check-in starts the fire." },
                        color = EmberColors.Secondary, style = MaterialTheme.typography.bodyMedium)
                }
                if (androidx.compose.ui.platform.LocalDensity.current.fontScale < 1.4f) Flame(Modifier.size(56.dp))
            }
            Row(Modifier.fillMaxWidth()) {
                StatValue(stats.best, "Best streak", Modifier.weight(1f))
                StatValue(stats.total, "Total days", Modifier.weight(1f))
            }
        }
        nextStepControls?.invoke()
        if (!task.archived) {
            if (startFocus != null) PillButton("Start focus session", startFocus, Modifier.fillMaxWidth(), icon = Lucide.Play, filled = true)
            focusControls?.invoke()
        }
        if (notebook != null) PillButton("Notebook & activity", notebook, Modifier.fillMaxWidth(), icon = Lucide.BookOpen)
        if (!task.archived) {
            PillButton(
                label = if (stats.completedToday) "Undo today's completion" else "Complete today",
                onClick = { complete(!stats.completedToday) },
                modifier = Modifier.fillMaxWidth(),
                icon = Lucide.Check,
                filled = !stats.completedToday,
            )
        }
        PlainCard(Modifier.fillMaxWidth()) {
            SectionTitle("Your consistency", "12 weeks")
            ActivityHeatmap(history.map { LocalDate.parse(it.date) }.toSet(), state.today)
        }
        if (!task.archived) {
            PlainCard(Modifier.fillMaxWidth()) {
                SectionTitle("Today's note")
                OutlinedTextField(note, { if (it.length <= 2000) note = it }, label = { Text("What did you work on?") },
                    modifier = Modifier.fillMaxWidth(), minLines = 3, enabled = stats.completedToday,
                    supportingText = { Text(if (stats.completedToday) "${note.length} / 2,000" else "Complete today to add a note.") })
                PillButton("Save note", { note = note.trim(); saveNote(note) }, Modifier.fillMaxWidth(), icon = Lucide.Check,
                    enabled = stats.completedToday && note != todayEntry?.note)
            }
            PillButton(if (task.sourceProvider == TaskSourceProvider.GOOGLE_TASKS) "Remove from Ember" else "Archive task",
                { confirmArchive = true }, Modifier.fillMaxWidth(), icon = Lucide.Archive, destructive = true)
        }
        Spacer(Modifier.height(16.dp))
    }
    val removingGoogle = task.sourceProvider == TaskSourceProvider.GOOGLE_TASKS
    if (confirmArchive) AlertDialog(onDismissRequest = { confirmArchive = false },
        title = { Text(if (removingGoogle) "Remove from Ember?" else "Archive this task?") },
        text = { Text(if (removingGoogle) "It leaves Ember and won't come back on sync. Nothing changes in Google Tasks. Its focus time stays in your practice pool. Any active session for it will be cancelled."
            else "Any active session for this task will be cancelled. Saved notes and history stay. You can restore the task from Settings.") },
        confirmButton = { PillButton(if (removingGoogle) "Remove" else "Archive", { confirmArchive = false; archive() }, filled = true, destructive = true) },
        dismissButton = { PillButton("Cancel", { confirmArchive = false }) })
}

@Composable
fun TaskEditor(existing: TaskRecord?, categories: List<CategoryRecord>, errorMessage: String?, back: () -> Unit,
               addCategory: (String, (String) -> Unit) -> Unit,
               initialCategoryId: String? = null,
               save: (String, String, String?, Int, Int, Int, String?) -> Unit) {
    val key = existing?.id ?: "new:${initialCategoryId.orEmpty()}"
    // Title, notes and due date of a Google task come from Google Tasks and are refreshed on every sync.
    val fromGoogle = existing?.sourceProvider == TaskSourceProvider.GOOGLE_TASKS
    var name by rememberSaveable(key) { mutableStateOf(existing?.name.orEmpty()) }
    var description by rememberSaveable(key) { mutableStateOf(existing?.description.orEmpty()) }
    var categoryId by rememberSaveable(key) { mutableStateOf(if (existing == null) initialCategoryId else existing.categoryId) }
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
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenHeader(if (existing == null) "A new commitment" else "Edit your task", back = back)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TaskSymbol(icon, EmberColors.accent(accent))
            Text("Small steps. Lasting momentum.", color = EmberColors.Muted, style = MaterialTheme.typography.bodyMedium)
        }
        PlainCard(Modifier.fillMaxWidth()) {
            if (fromGoogle) Meta("From Google Tasks: edit the title, notes and due date there. Ember keeps them in sync.")
            OutlinedTextField(name, { if (it.length <= 80) { name = it; error = null } }, label = { Text("Task name") },
                placeholder = { Text("ML: Learn XGBoost") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !fromGoogle,
                isError = error != null, supportingText = { Text(error ?: "Start with a topic and a colon to pool its hours, e.g. ML: … · ${name.length} / 80") })
            OutlinedTextField(description, { if (it.length <= 2000) description = it }, label = { Text("Description (optional)") },
                placeholder = { Text("What counts as a good day for this task?") }, modifier = Modifier.fillMaxWidth(), minLines = 3, enabled = !fromGoogle,
                supportingText = { Text("${description.length} / 2,000") })
            OutlinedTextField(
                value = dueDate,
                onValueChange = { if (it.length <= 10) dueDate = it },
                label = { Text("Due date (optional, YYYY-MM-DD)") },
                placeholder = { Text("2026-12-15") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !fromGoogle,
                trailingIcon = {
                    if (dueDate.isNotEmpty() && !fromGoogle) RoundIcon(Lucide.X, "Clear due date", { dueDate = "" })
                },
            )
        }
        PlainCard(Modifier.fillMaxWidth()) {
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
            if (!fromGoogle) {
                SectionTitle("Category")
                Meta("Manage, University and Projects each get a column on Today.")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(categoryId == null, { categoryId = null }, label = { Text("Uncategorized") }) }
                    items(categories, key = { it.id }) { c -> FilterChip(categoryId == c.id, { categoryId = c.id }, label = { Text(c.name) }) }
                }
                PillButton("Create category", { showCategory = true }, icon = Lucide.Plus)
            }
            SectionTitle("Choose a symbol")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(taskSymbols.indices.toList()) { index ->
                    FilterChip(icon == index, { icon = index }, label = { Text(taskSymbols[index], fontFamily = GeistMono) })
                }
            }
            SectionTitle("Accent")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EmberColors.Accents.forEachIndexed { index, color ->
                    FilledTonalIconButton(onClick = { accent = index }, colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = color.copy(alpha = 0.16f)),
                        modifier = Modifier.size(48.dp)) {
                        if (accent == index) Icon(Lucide.Check, "Accent ${index + 1}, selected", Modifier.size(18.dp), tint = color)
                        else Box(Modifier.size(20.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
                            Text("${index + 1}", color = EmberColors.Background, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        PlainCard(Modifier.fillMaxWidth()) {
            Meta(if (fromGoogle) "A Google task is done once: completing it here also completes it in Google Tasks."
                else "One completion per day. Miss a day and your current streak resets; your best stays saved.")
        }
        PillButton(
            label = if (saving) "Saving…" else if (existing == null) "Create task" else "Save changes",
            onClick = {
                if (name.trim().isEmpty()) error = "Give your task a name."
                else { saving = true; save(name, description, categoryId, icon, accent, priority, dueDate.trim().takeIf { it.isNotEmpty() }) }
            },
            modifier = Modifier.fillMaxWidth(),
            icon = Lucide.Check,
            filled = true,
            enabled = !saving,
        )
        Spacer(Modifier.height(16.dp))
    }
    if (showCategory) AlertDialog(onDismissRequest = { if (!categorySaving) showCategory = false },
        title = { Text("Create category") }, text = {
            OutlinedTextField(categoryName, { if (it.length <= 40) { categoryName = it; categoryError = null } }, label = { Text("Category name") },
                placeholder = { Text("Machine learning") }, singleLine = true, isError = categoryError != null,
                supportingText = { Text(categoryError ?: "${categoryName.length} / 40") })
        }, confirmButton = {
            PillButton(
                label = if (categorySaving) "Creating…" else "Create",
                onClick = {
                    if (categories.any { it.name.equals(categoryName.trim(), ignoreCase = true) }) categoryError = "That category already exists."
                    else {
                        categorySaving = true
                        addCategory(categoryName) { id -> categoryId = id; showCategory = false; categoryName = ""; categorySaving = false }
                    }
                },
                enabled = categoryName.isNotBlank() && !categorySaving,
                filled = true,
            )
        }, dismissButton = { PillButton("Cancel", { showCategory = false }, enabled = !categorySaving) })
}
