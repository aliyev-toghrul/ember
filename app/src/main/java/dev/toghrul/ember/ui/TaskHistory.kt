package dev.toghrul.ember.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.data.EmberState
import dev.toghrul.ember.data.androidClock
import dev.toghrul.ember.reminders.formatTimer
import androidx.compose.ui.platform.LocalContext
import dev.toghrul.ember.domain.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun TaskNotebook(task: TaskRecord, state: EmberState, back: () -> Unit, openSession: (String) -> Unit) {
    val now = androidClock(LocalContext.current)
    var notebook by rememberSaveable(task.id) { mutableStateOf(true) }
    var notesOnly by rememberSaveable(task.id) { mutableStateOf(false) }
    val sessions = if(notebook) notebookEntries(task.id,state.sessions) else state.sessions.filter { it.taskId == task.id }
    val days = state.completions.filter { it.taskId == task.id && it.date <= state.today.toString() && (!notesOnly || it.note.isNotBlank()) }.sortedByDescending { it.date }
    val shown = sessions.filter { !notesOnly || it.note.isNotBlank() || it.title.isNotBlank() }
    val steps = if (!notebook && !notesOnly) state.nextSteps.filter { it.taskId == task.id } else emptyList()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), contentPadding = PaddingValues(top = 20.dp,bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenHeader("Notebook", task.name, back = back) }
        item { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(notebook,{ notebook = true },label = { Text("Learning notes") })
            FilterChip(!notebook,{ notebook = false },label = { Text("All activity") })
        } }
        if(!notebook) item { FilterChip(notesOnly,{ notesOnly = !notesOnly },label = { Text("With notes") }) }
        if(shown.isEmpty() && (notebook || days.isEmpty()) && steps.isEmpty()) item {
            Text(if(notebook) "Your next idea belongs here." else if(notesOnly) "No saved notes yet." else "No activity recorded yet.", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 24.dp))
            Text(if(notebook) "Start a focus session and save an optional topic title or note. Each entry stays with this task." else "Your completed days and sessions will appear here.", color = EmberColors.Muted, modifier = Modifier.padding(top = 8.dp))
        }
        items(shown,key = { "session:${it.id}" }) { s ->
            Card(onClick = { openSession(s.id) }, colors = CardDefaults.cardColors(containerColor = EmberColors.Surface), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Text(s.title.ifBlank { if(s.kind == SessionKind.BREAK) "Break" else "Focus session" }, style = MaterialTheme.typography.titleMedium)
                    val stamp = Instant.ofEpochMilli(s.startedAtMs).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm z"))
                    Text(stamp, style = MaterialTheme.typography.labelSmall, color = EmberColors.Muted, modifier = Modifier.padding(top = 6.dp))
                    Text("${formatTimer(s.durationMs - remainingMillis(s,now))} elapsed · ${s.status.name.lowercase()}", color = EmberColors.accent(task.accent), modifier = Modifier.padding(top = 8.dp))
                    if(s.note.isNotBlank()) Text(s.note, maxLines = 4, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 12.dp))
                    Text("Open entry", color = EmberColors.accent(task.accent), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp))
                }
            }
        }
        if (steps.isNotEmpty()) item { SectionTitle("Next step history") }
        items(steps, key = { "step:${it.id}" }) { step ->
            Surface(color = EmberColors.Surface, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Text(when { step.activeSlot != null -> "Current next step"; step.completed -> "Done"; else -> "Previous step" },
                        style = MaterialTheme.typography.labelLarge, color = EmberColors.accent(task.accent))
                    Text(step.text, modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge)
                    Text(Instant.ofEpochMilli(step.createdAtMs).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm")),
                        modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelSmall, color = EmberColors.Muted)
                }
            }
        }
        if(!notebook && days.isNotEmpty()) item { SectionTitle("Daily check-ins") }
        if(!notebook) items(days,key = { "day:${it.date}" }) { e ->
            var expanded by rememberSaveable(e.taskId,e.date) { mutableStateOf(false) }
            Surface(color = EmberColors.Surface,shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Text(e.date,style = MaterialTheme.typography.titleMedium)
                    Text(e.note.ifBlank { "No note" }, maxLines = if(expanded) Int.MAX_VALUE else 4, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp), color = if(e.note.isBlank()) EmberColors.Muted else MaterialTheme.colorScheme.onSurface)
                    if(e.note.isNotBlank()) TextButton(onClick = { expanded = !expanded }) { Text(if(expanded) "Collapse note" else "Read full note") }
                }
            }
        }
    }
}
