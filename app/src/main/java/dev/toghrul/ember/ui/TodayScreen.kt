package dev.toghrul.ember.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.data.EmberState
import dev.toghrul.ember.data.androidClock
import dev.toghrul.ember.domain.*
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(state: EmberState, openTask: (String) -> Unit, start: (String) -> Unit,
    openWork: (String) -> Unit, progress: () -> Unit, recall: () -> Unit,
    addTask: () -> Unit, settings: () -> Unit, complete: (String, Boolean) -> Unit,
    usage: UsagePanelState? = null, refreshUsage: () -> Unit = {}, setupUsage: () -> Unit = {},
    coreReadFailed: Boolean = false, retryCore: () -> Unit = {},calendar:(()->Unit)?=null,openUsageDay:(()->Unit)?=null,
    openAnalytics: (() -> Unit)? = null, openPlanner: (() -> Unit)? = null, openReading: (() -> Unit)? = null) {
    val tasks = state.tasks.filter { !it.archived }
    val continuing = tasks.filter { task -> currentNextStep(task.id, state.nextSteps) != null || state.growth.outcomes.any { it.taskId == task.id && it.activeSlot == 1 } || state.growth.work.any { w -> w.savedAtMs != null && state.sessions.any { it.id == w.sessionId && it.taskId == task.id } } }
        .sortedByDescending { task -> state.sessions.filter { it.taskId == task.id }.maxOfOrNull { it.startedAtMs } ?: 0 }.take(2)
    val due = state.growth.prompts.count { p -> !p.archived && p.nextDate != null && p.nextDate <= state.today.toString() && state.sessions.any { s -> s.id == p.sourceSessionId && tasks.any { it.id == s.taskId } } }
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val stacked = maxWidth < 340.dp || fontScale >= 1.5f
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Column(Modifier.weight(1f)) {
                        Meta(state.today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)))
                        Text("Today", style = MaterialTheme.typography.headlineLarge)
                    }
                    if (calendar != null) RoundIcon(Lucide.Calendar, "Calendar", calendar)
                    RoundIcon(Lucide.Settings, "Settings", settings)
                }
            }
            if (coreReadFailed) item {
                PlainCard(Modifier.fillMaxWidth()) {
                    Text("Could not read saved Ember data. Any previous data is retained.")
                    PillButton("Retry saved data", retryCore, icon = Lucide.RefreshCw)
                }
            }
            if (state.loading) item { CircularProgressIndicator() }
            item { FocusTimeWidget(state, openAnalytics, stacked) }
            item {
                if (stacked) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        PoolWidget(state, Modifier.fillMaxWidth(), progress)
                        StreakWidget(state, Modifier.fillMaxWidth(), stacked = true)
                    }
                } else {
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PoolWidget(state, Modifier.weight(1f).fillMaxHeight(), progress)
                        StreakWidget(state, Modifier.weight(1f).fillMaxHeight(), stacked = false)
                    }
                }
            }
            item { ReadingWidget(state, openReading) }
            items(continuing, key = { "continue:${it.id}" }) { task ->
                val outcome = state.growth.outcomes.firstOrNull { it.taskId == task.id && it.activeSlot == 1 }
                val milestone = state.growth.milestones.firstOrNull { it.outcomeId == outcome?.id && it.currentSlot == 1 }
                val latest = state.growth.work.filter { w -> w.savedAtMs != null && state.sessions.any { it.id == w.sessionId && it.taskId == task.id } }.maxByOrNull { it.savedAtMs!! }
                GlowCard(Hue.Neutral, Modifier.fillMaxWidth(), title = "Pick up · ${task.name}", icon = Lucide.Target, strength = 0.7f) {
                    Text(milestone?.title ?: outcome?.title ?: "Your next step", style = MaterialTheme.typography.titleLarge)
                    Text(currentNextStep(task.id, state.nextSteps)?.text ?: "Choose a concrete first step before starting.", color = EmberColors.Secondary)
                    if (milestone != null) Meta("Done means: ${milestone.finishCondition}")
                    if (latest?.blocker?.isNotBlank() == true) Text("Left unresolved: ${latest.blocker}", color = EmberColors.Gold, style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Continue", { start(task.id) }, icon = Lucide.Play, filled = true)
                        if (latest != null) PillButton("Previous work", { openWork(latest.sessionId) }, icon = Lucide.ChevronRight)
                    }
                }
            }
            if (due > 0 || openPlanner != null) item {
                if (stacked) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (openPlanner != null) GlowCard(Hue.Plan, Modifier.fillMaxWidth(), title = "Plan", icon = Lucide.ListTodo, onClick = openPlanner, strength = 0.8f) {
                            Text("What fits the time you have", style = MaterialTheme.typography.titleMedium)
                        }
                        if (due > 0) GlowCard(Hue.Recall, Modifier.fillMaxWidth(), title = "Recall", icon = Lucide.Brain, onClick = recall, strength = 0.8f) {
                            Text("$due ready to revisit", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (openPlanner != null) GlowCard(Hue.Plan, Modifier.weight(1f).fillMaxHeight(), title = "Plan", icon = Lucide.ListTodo, onClick = openPlanner, strength = 0.8f) {
                            Text("What fits the time you have", style = MaterialTheme.typography.titleMedium)
                        }
                        if (due > 0) GlowCard(Hue.Recall, Modifier.weight(1f).fillMaxHeight(), title = "Recall", icon = Lucide.Brain, onClick = recall, strength = 0.8f) {
                            Text("$due ready to revisit", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Tasks", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    if (tasks.isNotEmpty()) Meta("${tasks.count { statistics(it, state.completions, state.today).completedToday }} of ${tasks.size} done", Modifier.padding(end = 8.dp))
                    RoundIcon(Lucide.Plus, "New task", addTask)
                }
            }
            if (tasks.isEmpty() && !state.loading) item {
                PlainCard(Modifier.fillMaxWidth()) {
                    Text("Start with one small commitment.")
                    PillButton("Create your first task", addTask, icon = Lucide.Plus, filled = true)
                }
            }
            items(tasks, key = { it.id }) { task -> TaskRow(task, state, openTask, start, complete) }
            if (usage != null) item { UsageSummary(usage, refreshUsage, setupUsage, openUsageDay) }
        }
    }
}

@Composable
private fun TaskRow(task: TaskRecord, state: EmberState, openTask: (String) -> Unit, start: (String) -> Unit, complete: (String, Boolean) -> Unit) {
    val stats = statistics(task, state.completions, state.today)
    val accent = EmberColors.accent(task.accent)
    PlainCard(Modifier.fillMaxWidth(), onClick = { openTask(task.id) }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (LocalDensity.current.fontScale < 1.5f) TaskSymbol(task.icon, accent)
            Column(Modifier.weight(1f)) {
                Text(task.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val meta = buildList {
                    add("${stats.current}d streak")
                    if (task.priority != TaskPriority.MEDIUM.value) add(TaskPriority.fromValue(task.priority).name.lowercase().replaceFirstChar { it.uppercase() })
                    if (task.dueDate != null) add("due ${task.dueDate}")
                    if (task.sourceProvider == TaskSourceProvider.GOOGLE_TASKS) add("Google Tasks")
                }
                Meta(meta.joinToString(" · "))
            }
            RoundIcon(Lucide.Play, "Focus on ${task.name}", { start(task.id) })
            RoundIcon(Lucide.Check, if (stats.completedToday) "Undo today for ${task.name}" else "Complete ${task.name} today",
                { complete(task.id, !stats.completedToday) }, filled = stats.completedToday)
        }
    }
}

@Composable
private fun FocusTimeWidget(state: EmberState, openAnalytics: (() -> Unit)?, stacked: Boolean) {
    var range by rememberSaveable { mutableStateOf(TimeRange.WEEK) }
    val context = LocalContext.current
    val summary = remember(state.sessions, state.today, range) {
        recordedTime(state.sessions, rangeStart(range, state.today), state.today, ZoneId.systemDefault(), androidClock(context))
    }
    GlowCard(Hue.Focus, Modifier.fillMaxWidth(), title = "Focus time", icon = Lucide.Flame, onClick = openAnalytics, trailing = {
        if (!stacked) PillToggle(TimeRange.entries, range, { when (it) { TimeRange.TODAY -> "D"; TimeRange.WEEK -> "W"; TimeRange.MONTH -> "M" } }, { range = it })
    }) {
        if (stacked) PillToggle(TimeRange.entries, range, { when (it) { TimeRange.TODAY -> "D"; TimeRange.WEEK -> "W"; TimeRange.MONTH -> "M" } }, { range = it })
        Column {
            Figure(summary.activeMs?.let(::formatDuration) ?: "No record",
                style = if (stacked) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displayMedium)
            val day = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
            Meta("n = ${summary.sessions} sessions · " + if (summary.first == summary.last) day.format(summary.first) else "${day.format(summary.first)} – ${day.format(summary.last)}")
        }
        if (summary.days.size > 1) {
            val labels = if (range == TimeRange.WEEK) summary.days.map { it.date.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, Locale.ENGLISH) } else emptyList()
            val recorded = summary.days.count { it.activeMs != null }
            HighlightBars(summary.days.map { it.activeMs }, summary.days.lastIndex, labels, EmberColors.Gold,
                description = "Daily recorded focus time. $recorded of ${summary.days.size} days have a record; today is highlighted.")
        } else summary.byTask.take(3).forEach { (taskId, ms) ->
            Row(Modifier.fillMaxWidth()) {
                Text(state.tasks.firstOrNull { it.id == taskId }?.name ?: "Removed task", Modifier.weight(1f), color = EmberColors.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Meta(formatDuration(ms), color = EmberColors.Text)
            }
        }
    }
}

@Composable
private fun PoolWidget(state: EmberState, modifier: Modifier, open: () -> Unit) {
    val context = LocalContext.current
    val pools = remember(state.sessions) { practicePools(state.sessions, androidClock(context)) }
    val top = pools.firstOrNull()
    GlowCard(Hue.Practice, modifier, title = "Practice pool", icon = Lucide.Hourglass, onClick = open) {
        val hours = top?.hours ?: 0.0
        Row(verticalAlignment = Alignment.Bottom) {
            DotMatrix("${hours.toInt()}h", dot = 3.5.dp)
        }
        Meta(if (top == null) "of 10,000 h · start a session to fill it"
            else "${state.tasks.firstOrNull { it.id == top.taskId }?.name ?: "Removed task"} · ${String.format(Locale.ENGLISH, "%.2f", top.shareOfPool * 100)}% of 10k h", maxLinesOne = true)
        // One dot per hour of the current 50-hour block, so early progress is visible.
        val lit = (hours % 50).toInt()
        DotGrid(lit, 50, 10, Hue.Practice.color.copy(alpha = 1f), description = "$lit of 50 hours in the current block")
    }
}

@Composable
private fun Meta(text: String, maxLinesOne: Boolean) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = EmberColors.Muted, maxLines = if (maxLinesOne) 2 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun StreakWidget(state: EmberState, modifier: Modifier, stacked: Boolean = false) {
    val tasks = state.tasks.filter { !it.archived }
    val best = tasks.maxOfOrNull { statistics(it, state.completions, state.today).current } ?: 0
    val doneDays = remember(state.completions) { state.completions.map { it.date }.toSet() }
    GlowCard(Hue.Streak, modifier, title = "Streak", icon = Lucide.Sprout) {
        DotMatrix("${best}d", dot = 3.5.dp)
        Meta(if (best == 0) "Complete a task today to start" else "Longest current streak")
        if (!stacked) Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().semantics { contentDescription = "Last 7 days: ${(6 downTo 0).count { state.today.minusDays(it.toLong()).toString() in doneDays }} with a completion" },
            horizontalArrangement = Arrangement.SpaceBetween) {
            (6 downTo 0).forEach { back ->
                val date = state.today.minusDays(back.toLong())
                val on = date.toString() in doneDays
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(12.dp).clip(CircleShape).then(if (on) Modifier.background(EmberColors.Text) else Modifier.border(1.dp, EmberColors.Muted, CircleShape)))
                    Text(date.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, Locale.ENGLISH), style = MaterialTheme.typography.labelSmall,
                        color = if (back == 0) EmberColors.Text else EmberColors.Muted)
                }
            }
        }
    }
}

@Composable
private fun ReadingWidget(state: EmberState, openReading: (() -> Unit)?) {
    val goal = state.readingGoals.filter { !it.archived && it.finishedAtMs == null }.minByOrNull { it.createdAtMs }
    GlowCard(Hue.Reading, Modifier.fillMaxWidth(), title = "Reading", icon = Lucide.BookOpen, onClick = openReading,
        trailing = { if (goal != null) Meta("${state.readingGoals.count { !it.archived && it.finishedAtMs == null }} active") }) {
        if (goal == null) {
            Text("Set a finish date for a book and log your page each day", style = MaterialTheme.typography.titleMedium)
            if (openReading != null) PillButton("Add a book", openReading, icon = Lucide.Plus, filled = true)
        } else {
            val p = remember(goal, state.readingLogs, state.today) { readingProgress(goal, state.readingLogs, state.today) }
            Column {
                Text(goal.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (goal.author != null) Meta(goal.author)
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DotMatrix("${p.currentPage}", dot = 4.dp)
                Meta("/ ${goal.totalPages} pages", Modifier.padding(bottom = 2.dp))
                Spacer(Modifier.weight(1f))
                Meta(if (p.pagesToday != null) "+${p.pagesToday} today" else "Not logged today", Modifier.padding(bottom = 2.dp),
                    color = if (p.pagesToday != null) EmberColors.Text else EmberColors.Muted)
            }
            PageBar(readingFraction(goal, p))
            Meta(readingPlanLine(goal, p))
        }
    }
}

@Composable
fun PageBar(fraction: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(EmberColors.Text.copy(alpha = 0.12f))) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(EmberColors.Text))
    }
}

fun readingPlanLine(goal: ReadingGoalRecord, p: ReadingProgress): String {
    val target = LocalDate.parse(goal.targetDate).format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))
    return when {
        p.finished -> "Finished"
        p.neededPerDay == null -> "Target date $target has passed · ${p.pagesLeft} pages left"
        else -> "${p.neededPerDay} pages a day to finish by $target · ${p.daysLeft} ${if (p.daysLeft == 1) "day" else "days"} left"
    }
}
