package dev.toghrul.ember.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.data.EmberState
import dev.toghrul.ember.data.EmberViewModel
import dev.toghrul.ember.domain.*
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Flexible, page-based reading: no daily minimum, pace, finish date or streak pressure.
 * `ReadingGoalRecord.targetDate` is still stored (as the start date) so DB v7 and backups stay compatible.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReadingScreen(state: EmberState, model: EmberViewModel) {
    var adding by rememberSaveable { mutableStateOf<String?>(null) } // "" for a blank form, else a suggested title
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val active = state.readingGoals.filter { !it.archived && it.finishedAtMs == null }
    val finished = state.readingGoals.filter { !it.archived && it.finishedAtMs != null }
    val queue = readingQueue.filter { s -> state.readingGoals.none { it.title.equals(s.title, ignoreCase = true) } }
    val first = initialReadingSuggestion(state.readingGoals)
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Meta("${active.size} active · ${finished.size} finished")
                    Text("Reading", style = MaterialTheme.typography.headlineLarge)
                }
                RoundIcon(Lucide.Plus, "Add a book", { adding = "" })
            }
        }
        if (active.isEmpty()) item {
            GlowCard(Hue.Reading, Modifier.fillMaxWidth(), title = "Start a book", icon = Lucide.BookOpen) {
                Column {
                    Text("${first.title} · ${first.author}", style = MaterialTheme.typography.titleMedium)
                    Meta(READING_ROUTINE_NOTE)
                }
                Text("Log the page you reach whenever you read. Set the page count to match your PDF.", color = EmberColors.Secondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Start ${first.title}", { adding = first.title }, icon = Lucide.BookOpen, filled = true)
                    PillButton("Another book", { adding = "" }, icon = Lucide.Plus)
                }
            }
        }
        items(active, key = { it.id }) { goal -> BookCard(goal, state, model) { editing = goal.id } }
        if (queue.isNotEmpty()) {
            item { Text("Up next", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 4.dp, top = 12.dp)) }
            items(queue, key = { "queue:${it.title}" }) { book ->
                PlainCard(Modifier.fillMaxWidth(), onClick = { adding = book.title }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(book.title, style = MaterialTheme.typography.titleMedium)
                            Meta("${book.author} · ~${book.pages} pages in print")
                        }
                        RoundIcon(Lucide.Plus, "Add ${book.title}", { adding = book.title })
                    }
                }
            }
        }
        if (finished.isNotEmpty()) {
            item { Text("Finished", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 4.dp, top = 12.dp)) }
            items(finished, key = { "done:${it.id}" }) { goal ->
                PlainCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(goal.title, style = MaterialTheme.typography.titleMedium)
                            val days = state.readingLogs.count { it.goalId == goal.id }
                            Meta("${goal.totalPages} pages · logged on $days ${if (days == 1) "day" else "days"}")
                        }
                        RoundIcon(Lucide.Archive, "Hide ${goal.title}", { model.archiveReadingGoal(goal, true) })
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
    adding?.let { suggested ->
        AddBookDialog(readingQueue.firstOrNull { it.title == suggested }, { adding = null }) { title, author, pages, startPage ->
            // No finish date: the start date fills the stored target so the schema stays unchanged.
            model.addReadingGoal(title, author, pages, startPage, LocalDate.now()) { adding = null }
        }
    }
    state.readingGoals.firstOrNull { it.id == editing }?.let { goal ->
        EditBookDialog(goal, { editing = null }, { pages -> model.updateReadingGoal(goal, pages, LocalDate.parse(goal.targetDate)) { editing = null } },
            archive = { model.archiveReadingGoal(goal, true); editing = null }, delete = { model.deleteReadingGoal(goal); editing = null })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookCard(goal: ReadingGoalRecord, state: EmberState, model: EmberViewModel, edit: () -> Unit) {
    val p = remember(goal, state.readingLogs, state.today) { readingProgress(goal, state.readingLogs, state.today) }
    var page by rememberSaveable(goal.id, p.currentPage) { mutableStateOf("") }
    GlowCard(Hue.Reading, Modifier.fillMaxWidth(), title = goal.title, icon = Lucide.BookOpen, trailing = { RoundIcon(Lucide.Pencil, "Edit ${goal.title}", edit) }) {
        if (goal.author != null) Meta(goal.author)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DotMatrix("${p.currentPage}", dot = 5.dp)
            Meta("/ ${goal.totalPages} pages", Modifier.padding(bottom = 4.dp))
        }
        PageBar(readingFraction(goal, p))
        Text(continueLine(p), style = MaterialTheme.typography.bodyMedium, color = EmberColors.Secondary)
        Meta(READING_ROUTINE_NOTE)
        HighlightBars(p.week.map { it.pages?.toLong() }, p.week.lastIndex,
            p.week.map { it.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH) }, EmberColors.Gold,
            description = "Pages read in the last 7 days. ${p.recordedDaysInWeek} of 7 days have a record.")
        val recent = listOfNotNull(
            p.pagesToday?.let { "$it pages today" },
            p.recentPerRecordedDay?.let { String.format(Locale.ENGLISH, "%.0f per recorded day", it) },
        )
        if (recent.isNotEmpty()) Meta(recent.joinToString(" · "))
        // Logging: quick steps add to the current page; the field takes the exact page reached. Any amount counts.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 10, 20, 30).forEach { n ->
                FilterChip(selected = false, onClick = { model.logReadingPage(goal, (p.currentPage + n).coerceAtMost(goal.totalPages)) }, label = { Text("+$n") })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(page, { v -> if (v.length <= 5 && v.all(Char::isDigit)) page = v }, Modifier.weight(1f), singleLine = true,
                label = { Text("Page reached") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Button(enabled = page.toIntOrNull() != null, onClick = { page.toIntOrNull()?.let { model.logReadingPage(goal, it) { page = "" } } }) { Text("Save") }
        }
        if (p.pagesToday != null) PillButton("Clear today's entry", { model.logReadingPage(goal, null) }, icon = Lucide.Trash, destructive = true)
    }
}

@Composable
private fun AddBookDialog(suggestion: BookSuggestion?, dismiss: () -> Unit, save: (String, String?, Int, Int) -> Unit) {
    var title by rememberSaveable { mutableStateOf(suggestion?.title.orEmpty()) }
    var author by rememberSaveable { mutableStateOf(suggestion?.author.orEmpty()) }
    var pages by rememberSaveable { mutableStateOf(suggestion?.pages?.toString().orEmpty()) }
    var startPage by rememberSaveable { mutableStateOf("0") }
    val total = pages.toIntOrNull()
    val from = startPage.toIntOrNull() ?: 0
    val valid = title.isNotBlank() && total != null && total > from
    AlertDialog(onDismissRequest = dismiss, title = { Text("Add a book") },
        text = {
            Column(Modifier.imePadding().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(title, { if (it.length <= MAX_BOOK_TITLE) title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(author, { if (it.length <= MAX_BOOK_TITLE) author = it }, label = { Text("Author (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(pages, { v -> if (v.length <= 5 && v.all(Char::isDigit)) pages = v }, Modifier.fillMaxWidth(), label = { Text("Total pages (your PDF/edition)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(startPage, { v -> if (v.length <= 5 && v.all(Char::isDigit)) startPage = v }, Modifier.fillMaxWidth(), label = { Text("Current page") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                if (suggestion != null) Meta("~${suggestion.pages} is a print estimate; change it to match your PDF")
                Meta(READING_ROUTINE_NOTE)
            }
        },
        confirmButton = { PillButton("Add book", { save(title, author, total!!, from) }, enabled = valid, filled = true) },
        dismissButton = { PillButton("Cancel", dismiss) })
}

@Composable
private fun EditBookDialog(goal: ReadingGoalRecord, dismiss: () -> Unit, save: (Int) -> Unit, archive: () -> Unit, delete: () -> Unit) {
    var pages by rememberSaveable { mutableStateOf(goal.totalPages.toString()) }
    var confirmDelete by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = dismiss, title = { Text(goal.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(pages, { v -> if (v.length <= 5 && v.all(Char::isDigit)) pages = v }, label = { Text("Total pages (your PDF/edition)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Hide book", archive, icon = Lucide.Archive)
                    PillButton("Delete", { confirmDelete = true }, icon = Lucide.Trash, destructive = true)
                }
                if (confirmDelete) {
                    Text("Delete this book and all its page entries? This cannot be undone.", color = EmberColors.Error)
                    PillButton("Delete book and entries", delete, icon = Lucide.Trash, filled = true, destructive = true)
                }
            }
        },
        confirmButton = { PillButton("Save", { save(pages.toInt()) }, enabled = pages.toIntOrNull() != null, filled = true) },
        dismissButton = { PillButton("Cancel", dismiss) })
}
