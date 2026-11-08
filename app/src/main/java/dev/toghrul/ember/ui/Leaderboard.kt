package dev.toghrul.ember.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.toghrul.ember.data.EmberState
import dev.toghrul.ember.domain.rankTasks

@Composable
fun Leaderboard(state: EmberState, openTask: (String) -> Unit) {
    var range by rememberSaveable { mutableIntStateOf(30) }
    val ranked = remember(state.tasks, state.completions, state.today, range) {
        rankTasks(state.tasks, state.completions, state.today, range.takeUnless { it == 0 })
    }
    val total = ranked.sumOf { it.count }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenHeader("Where your energy goes", "Your personal leaderboard") }
        item { Text("Consistency makes the difference.", color = EmberColors.Muted, style = MaterialTheme.typography.bodyLarge) }
        item { LazyRow(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(7 to "7 days", 30 to "30 days", 0 to "All time").forEach { (days, label) ->
                item { FilterChip(range == days, { range = days }, label = { Text(label) }) }
            }
        } }
        item { Surface(color = EmberColors.Surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(total.toString(), fontSize = 40.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                    Text("recorded completions", color = EmberColors.Muted, style = MaterialTheme.typography.bodyMedium)
                }
                Flame(Modifier.size(64.dp))
            }
        } }
        item { SectionTitle("Task ranking", "${ranked.size} active tasks") }
        if (ranked.isEmpty()) {
            item { Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                Text("Create a task and start building your history.", color = EmberColors.Muted)
            } }
        } else {
            itemsIndexed(ranked, key = { _, item -> item.task.id }) { index, item ->
                val accent = EmberColors.accent(item.task.accent)
                Card(onClick = { openTask(item.task.id) }, colors = CardDefaults.cardColors(containerColor = EmberColors.Surface), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text((index + 1).toString().padStart(2, '0'), color = if (index == 0 && item.count > 0) EmberColors.Orange else EmberColors.Muted,
                                fontFamily = FontFamily.Monospace, modifier = Modifier.padding(end = 12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.task.name, style = MaterialTheme.typography.titleMedium)
                                val share = if (total == 0) 0 else (item.count * 100.0 / total).toInt()
                                Text("$share% of completions", style = MaterialTheme.typography.bodyMedium, color = EmberColors.Muted)
                            }
                            Text(item.count.toString(), fontFamily = FontFamily.Monospace, fontSize = 28.sp, color = accent, modifier = Modifier.padding(start = 12.dp))
                        }
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(progress = { if (total == 0) 0f else item.count.toFloat() / total },
                            modifier = Modifier.fillMaxWidth().height(4.dp), color = accent, trackColor = EmberColors.Raised)
                    }
                }
            }
        }
        item { Text("Ranked by completed days, not time spent or difficulty.", Modifier.padding(vertical = 8.dp), color = EmberColors.Muted, style = MaterialTheme.typography.bodyMedium) }
    }
}
