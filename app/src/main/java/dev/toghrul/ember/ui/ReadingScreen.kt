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
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val shortDate = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val paces = listOf(10, 20, 30, 40)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReadingScreen(state: EmberState, model: EmberViewModel) {
    var adding by rememberSaveable { mutableStateOf<String?>(null) } // "" for a blank form, else a suggested title
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val active = state.readingGoals.filter { !it.archived && it.finishedAtMs == null }
    val finished = state.readingGoals.filter { !it.archived && it.finishedAtMs != null }
    val queue = readingQueue.filter { s -> state.readingGoals.none { it.title.equals(s.title, ignoreCase = true) } }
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
                Text("Pick a book, choose a pace and Ember works out the finish date. Log the page you reach each day.", color = EmberColors.Secondary)
                Button(onClick = { adding = "" }) { Text("Add a book") }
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
                            Meta("${book.author} · ~${book.pages} pages · about ${daysToRead(book.pages, 20)} days at 20 a day")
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
                            Meta("${goal.totalPages} pages · logged on $days ${if (days == 1) "day" else "days"} · target was ${LocalDate.parse(goal.targetDate).format(shortDate)}")
                        }
                        RoundIcon(Lucide.Archive, "Hide ${goal.title}", { model.archiveReadingGoal(goal, true) })
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
    adding?.let { suggested ->
        AddBookDialog(readingQueue.firstOrNull { it.title == suggested }, state.today, { adding = null }) { title, author, pages, startPage, target ->
            model.addReadingGoal(title, author, pages, startPage, target) { adding = null }
        }
    }
    state.readingGoals.firstOrNull { it.id == editing }?.let { goal ->
        EditBookDialog(goal, state.today, { editing = null }, { pages, target -> model.updateReadingGoal(goal, pages, target) { editing = null } },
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
        Text(readingPlanLine(goal, p), style = MaterialTheme.typography.bodyMedium, color = EmberColors.Secondary)
        HighlightBars(p.week.map { it.pages?.toLong() }, p.week.lastIndex,
            p.week.map { it.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH) }, EmberColors.Gold,
            description = "Pages read in the last 7 days. ${p.recordedDaysInWeek} of 7 days have a record.")
        Meta(buildList {
            add(if (p.pagesToday != null) "${p.pagesToday} pages today" else "Not logged today")
            add("recorded on ${p.recordedDaysInWeek} of 7 days")
            p.recentPerRecordedDay?.let { add(String.format(Locale.ENGLISH, "%.0f per recorded day", it)) }
            if (p.streak > 1) add("${p.streak}-day run")
        }.joinToString(" · "))
        // Logging: quick steps add to the current page; the field takes the exact page reached.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 10, 20, 30).forEach { n ->
                FilterChip(selected = false, onClick = { model.logReadingPage(goal, (p.currentPage + n).coerceAtMost(goal.totalPages)) }, label = { Text("+$n") })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(page, { v -> if (v.length <= 5 && v.all(Char::isDigit)) page = v }, Modifier.weight(1f), singleLine = true,
                label = { Text("Page reached today") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Button(enabled = page.toIntOrNull() != null, onClick = { page.toIntOrNull()?.let { model.logReadingPage(goal, it) { page = "" } } }) { Text("Save") }
        }
        if (p.pagesToday != null) PillButton("Clear today's entry", { model.logReadingPage(goal, null) }, icon = Lucide.Trash, destructive = true)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddBookDialog(suggestion: BookSuggestion?, today: LocalDate, dismiss: () -> Unit, save: (String, String?, Int, Int, LocalDate) -> Unit) {
    var title by rememberSaveable { mutableStateOf(suggestion?.title.orEmpty()) }
    var author by rememberSaveable { mutableStateOf(suggestion?.author.orEmpty()) }
    var pages by rememberSaveable { mutableStateOf(suggestion?.pages?.toString().orEmpty()) }
    var startPage by rememberSaveable { mutableStateOf("0") }
    var pace by rememberSaveable { mutableStateOf(20) }
    val total = pages.toIntOrNull()
    val from = startPage.toIntOrNull() ?: 0
    val target = total?.takeIf { it > from }?.let { today.plusDays((daysToRead(it - from, pace) - 1).toLong()) }
    AlertDialog(onDismissRequest = dismiss, title = { Text("Add a book") },
        text = {
            Column(Modifier.imePadding().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(title, { if (it.length <= MAX_BOOK_TITLE) title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(author, { if (it.length <= MAX_BOOK_TITLE) author = it }, label = { Text("Author (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(pages, { v -> if (v.length <= 5 && v.all(Char::isDigit)) pages = v }, Modifier.weight(1f), label = { Text("Pages") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(startPage, { v -> if (v.length <= 5 && v.all(Char::isDigit)) startPage = v }, Modifier.weight(1f), label = { Text("Current page") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                if (suggestion != null) Meta("Page count is approximate; change it to match your copy")
                Text("Pace", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    paces.forEach { n -> FilterChip(selected = pace == n, onClick = { pace = n }, label = { Text("$n a day") }) }
                }
                Text(if (target != null) "Finish by ${target.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH))} · ${daysToRead(total - from, pace)} days"
                    else "Enter the page count to see a finish date", color = EmberColors.Secondary)
            }
        },
        confirmButton = { PillButton("Add book", { save(title, author, total!!, from, target!!) }, enabled = title.isNotBlank() && target != null, filled = true) },
        dismissButton = { PillButton("Cancel", dismiss) })
}

@Composable
private fun EditBookDialog(goal: ReadingGoalRecord, today: LocalDate, dismiss: () -> Unit, save: (Int, LocalDate) -> Unit, archive: () -> Unit, delete: () -> Unit) {
    var pages by rememberSaveable { mutableStateOf(goal.totalPages.toString()) }
    val currentTarget = LocalDate.parse(goal.targetDate)
    var days by rememberSaveable { mutableStateOf(maxOf(0L, java.time.temporal.ChronoUnit.DAYS.between(today, currentTarget)).toString()) }
    var confirmDelete by remember { mutableStateOf(false) }
    val target = days.toLongOrNull()?.let { today.plusDays(it) }
    AlertDialog(onDismissRequest = dismiss, title = { Text(goal.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(pages, { v -> if (v.length <= 5 && v.all(Char::isDigit)) pages = v }, label = { Text("Pages") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(days, { v -> if (v.length <= 4 && v.all(Char::isDigit)) days = v }, label = { Text("Days from today to finish") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                if (target != null) Meta("Target: ${target.format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ENGLISH))}")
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
        confirmButton = { PillButton("Save", { save(pages.toInt(), target!!) }, enabled = pages.toIntOrNull() != null && target != null, filled = true) },
        dismissButton = { PillButton("Cancel", dismiss) })
}
