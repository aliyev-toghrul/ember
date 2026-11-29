package dev.toghrul.ember.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.data.EmberState
import dev.toghrul.ember.domain.rankTasks

@Composable
fun Leaderboard(state: EmberState, openTask: (String) -> Unit, back: (() -> Unit)? = null) {
    var range by rememberSaveable { mutableIntStateOf(30) }
    val ranked = remember(state.tasks, state.completions, state.today, range) {
        rankTasks(state.tasks, state.completions, state.today, range.takeUnless { it == 0 })
    }
    val total = ranked.sumOf { it.count }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenHeader("Where your energy goes", "Personal leaderboard", back = back) }
        item {
            PillToggle(
                options = listOf(7, 30, 0),
                selected = range,
                label = { when (it) { 7 -> "7 days"; 30 -> "30 days"; else -> "All time" } },
                onSelect = { range = it },
            )
        }
        item {
            GlowCard(Hue.Practice, Modifier.fillMaxWidth(), title = "Recorded completions", icon = Lucide.Trophy, strength = 0.85f) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        DotMatrix(total.toString(), dot = 5.dp)
                        Meta("completed days across active tasks", Modifier.padding(top = 8.dp))
                    }
                    Flame(Modifier.size(56.dp))
                }
            }
        }
        item { SectionTitle("Task ranking", "${ranked.size} active tasks") }
        if (ranked.isEmpty()) {
            item {
                PlainCard(Modifier.fillMaxWidth()) {
                    Text("Create a task and start building your history.", color = EmberColors.Muted)
                }
            }
        } else {
            itemsIndexed(ranked, key = { _, item -> item.task.id }) { index, item ->
                val accent = EmberColors.accent(item.task.accent)
                PlainCard(Modifier.fillMaxWidth(), onClick = { openTask(item.task.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Meta((index + 1).toString().padStart(2, '0'), Modifier.padding(end = 12.dp),
                            color = if (index == 0 && item.count > 0) EmberColors.Orange else EmberColors.Muted)
                        Column(Modifier.weight(1f)) {
                            Text(item.task.name, style = MaterialTheme.typography.titleMedium)
                            val share = if (total == 0) 0 else (item.count * 100.0 / total).toInt()
                            Meta("$share% of completions")
                        }
                        Figure(item.count.toString(), Modifier.padding(start = 12.dp), style = MaterialTheme.typography.headlineMedium, color = accent)
                    }
                    PageBar(if (total == 0) 0f else item.count.toFloat() / total)
                }
            }
        }
        item { Meta("Ranked by completed days, not time spent or difficulty.", Modifier.padding(vertical = 4.dp)) }
    }
}
