package dev.toghrul.ember.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.toghrul.ember.data.EmberState
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun Dashboard(state: EmberState, openTask: (String) -> Unit, addTask: () -> Unit, settings: () -> Unit, complete: (String, Boolean) -> Unit) {
    var filter by rememberSaveable { mutableStateOf("all") }
    val active = state.tasks.filterNot { it.archived }
    val grouped = remember(state.completions) { state.completions.groupBy { it.taskId } }
    val stats = remember(active, state.completions, state.today) {
        active.associate { it.id to statistics(it, grouped[it.id].orEmpty(), state.today) }
    }
    val filtered = active.filter { filter == "all" || if (filter == "none") it.categoryId == null else it.categoryId == filter }
    val longest = stats.values.maxOfOrNull { it.current } ?: 0
    val done = stats.values.count { it.completedToday }
    val fontScale = LocalDensity.current.fontScale
    LaunchedEffect(state.categories) {
        if (!state.loading && filter !in listOf("all", "none") && state.categories.none { it.id == filter }) filter = "all"
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < 550.dp || fontScale > 1.3f
        val minimumHeight = (620 * fontScale.coerceAtLeast(1f)).dp
        val contentHeight = maxOf(maxHeight, minimumHeight)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState(), enabled = contentHeight > maxHeight)
            .height(contentHeight).padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
                Flame(Modifier.size(36.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Ember", style = MaterialTheme.typography.titleLarge, letterSpacing = (-0.5).sp)
                    Text(state.today.format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.ENGLISH)),
                        color = EmberColors.Muted, style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = settings) { Icon(Icons.Default.Settings, contentDescription = "Settings and backup") }
            }
            if (!compact) Text("Your daily build, Toghrul.", Modifier.padding(top = 8.dp, bottom = 16.dp),
                style = MaterialTheme.typography.headlineMedium)
            StreakHero(longest, done, active.size, compact)
            Spacer(Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                item { FilterChip(filter == "all", { filter = "all" }, label = { Text("All tasks") }) }
                items(state.categories, key = { it.id }) { c ->
                    FilterChip(filter == c.id, { filter = c.id }, label = { Text(c.name) })
                }
                if (active.any { it.categoryId == null }) item {
                    FilterChip(filter == "none", { filter = "none" }, label = { Text("Uncategorized") })
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Your tasks", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = addTask) {
                    Icon(Icons.Default.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("New task")
                }
            }
            if (state.loading) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else if (filtered.isEmpty()) {
                Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    if (!compact) Flame(Modifier.size(72.dp))
                    Text(if (active.isEmpty()) "Start with one small commitment." else "No tasks in this category.", style = MaterialTheme.typography.titleMedium)
                    Text(if (active.isEmpty()) "ML review, coding, reading — make it yours." else "Create a task or choose another category.",
                        Modifier.padding(top = 8.dp, bottom = 16.dp), color = EmberColors.Muted, style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = addTask) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Create your first task".takeIf { active.isEmpty() } ?: "Create task") }
                }
            } else {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val columns = if (maxWidth < 310.dp || fontScale > 1.45f || filtered.size == 1) 1 else 2
                    val rows = if (maxHeight >= 390.dp && fontScale <= 1.3f && filtered.size > 2) 2 else 1
                    val pages = filtered.chunked(columns * rows)
                    val pager = rememberPagerState(pageCount = { pages.size })
                    val scope = rememberCoroutineScope()
                    var previousFilter by rememberSaveable { mutableStateOf(filter) }
                    LaunchedEffect(filter, pages.size) {
                        if(previousFilter != filter) { previousFilter = filter; pager.scrollToPage(0) }
                        else if(pager.currentPage >= pages.size) pager.scrollToPage((pages.size - 1).coerceAtLeast(0))
                    }
                    Column {
                        HorizontalPager(pager, Modifier.weight(1f), pageSpacing = 12.dp, key = { it }) { page ->
                            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                repeat(rows) { row ->
                                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        repeat(columns) { col ->
                                            val task = pages[page].getOrNull(row * columns + col)
                                            if (task != null) TaskCard(task, stats.getValue(task.id), state.categories.firstOrNull { it.id == task.categoryId }?.name,
                                                Modifier.weight(1f).fillMaxHeight(), { openTask(task.id) }, { complete(task.id, !stats.getValue(task.id).completedToday) })
                                            else Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }, enabled = pager.currentPage > 0) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous task page")
                            }
                            Text("${pager.currentPage + 1} / ${pages.size}", style = MaterialTheme.typography.labelSmall, color = EmberColors.Muted)
                            IconButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }, enabled = pager.currentPage < pages.lastIndex) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next task page")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakHero(longest: Int, done: Int, total: Int, compact: Boolean) {
    Surface(shape = RoundedCornerShape(24.dp), border = BorderStroke(1.dp, EmberColors.Orange.copy(alpha = 0.22f)), color = EmberColors.Surface) {
        Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(EmberColors.Orange.copy(alpha = 0.07f), EmberColors.Surface)))
            .padding(horizontal = 20.dp, vertical = if (compact) 12.dp else 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Longest active streak", color = EmberColors.Muted, style = MaterialTheme.typography.bodyMedium)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(longest.toString().padStart(2, '0'), fontSize = if (compact) 40.sp else 56.sp,
                        fontWeight = FontWeight.SemiBold, letterSpacing = (-3).sp, lineHeight = 60.sp)
                    Text(if (longest == 1) "day" else "days", Modifier.padding(start = 8.dp, bottom = 8.dp), color = EmberColors.Gold)
                }
                LinearProgressIndicator(progress = { if (total == 0) 0f else done.toFloat() / total },
                    modifier = Modifier.fillMaxWidth().height(4.dp), color = EmberColors.Orange, trackColor = EmberColors.Raised)
                Text("$done of $total completed today", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelSmall, color = EmberColors.Muted)
            }
            if (LocalDensity.current.fontScale <= 1.3f) Flame(Modifier.padding(start = 16.dp).size(if (compact) 72.dp else 100.dp))
        }
    }
}

@Composable
private fun TaskCard(task: TaskRecord, stats: TaskStats, category: String?, modifier: Modifier, open: () -> Unit, complete: () -> Unit) {
    val accent = EmberColors.accent(task.accent)
    val border by animateColorAsState(if (stats.completedToday) accent.copy(alpha = 0.50f) else EmberColors.Border.copy(alpha = 0.65f), tween(180), label = "Completion feedback")
    Card(onClick = open, modifier = modifier, shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = EmberColors.Surface),
        border = BorderStroke(1.dp, border)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < 230.dp
        Column(Modifier.fillMaxSize().padding(if (compact) 12.dp else 16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TaskSymbol(task.icon, accent)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = complete, modifier = Modifier.background(if (stats.completedToday) accent else EmberColors.Raised, CircleShape)) {
                    Icon(if (stats.completedToday) Icons.Default.Check else Icons.Default.Add,
                        contentDescription = if (stats.completedToday) "Undo today's completion for ${task.name}" else "Complete ${task.name} today",
                        tint = if (stats.completedToday) EmberColors.Background else EmberColors.Muted)
                }
            }
            Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
            Text(task.name, style = MaterialTheme.typography.titleMedium, maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis)
            if (!compact) Text(category ?: "Uncategorized", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelSmall,
                color = EmberColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.weight(1f))
            Row(Modifier.padding(top = if (compact) 8.dp else 12.dp), verticalAlignment = Alignment.Bottom) {
                Text(stats.current.toString().padStart(2, '0'), fontSize = if (compact || stats.current > 99) 30.sp else 36.sp, fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium, color = if (stats.completedToday) accent else EmberColors.Text)
                Text("day streak", Modifier.weight(1f).padding(start = 6.dp, bottom = 7.dp), color = EmberColors.Muted,
                    style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(if (stats.completedToday) "Done for today" else "Ready when you are", style = MaterialTheme.typography.labelSmall,
                color = if (stats.completedToday) accent else EmberColors.Muted)
        }
        }
    }
}
