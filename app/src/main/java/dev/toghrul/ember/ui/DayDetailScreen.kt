package dev.toghrul.ember.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.domain.DayCoreData
import dev.toghrul.ember.domain.DayEntry
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DayDetailScreen(
    day: LocalDate,
    zoneId: String,
    core: DayCoreData?,
    loading: Boolean,
    error: String?,
    onBack: () -> Unit,
    usageContent: @Composable () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(EmberColors.Background),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Column {
                ScreenHeader("Day details", day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)),
                    back = onBack)
                Text("Day boundaries: $zoneId", color = EmberColors.Muted,
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (loading) item(key = "loading") {
            GrowthCard { Text("Loading saved activity…", color = EmberColors.Muted) }
        }
        if (error != null) item(key = "core-error") {
            GrowthCard {
                Text("Could not load saved activity.", color = EmberColors.Error)
                Text(error, style = MaterialTheme.typography.bodyMedium, color = EmberColors.Muted)
                Text("Return to the calendar and open this day again to retry.", color = EmberColors.Muted)
                if (core != null) Text("Previously loaded activity is shown below.", color = EmberColors.Gold)
            }
        }
        if (core != null) {
            daySection("completions", "Completions", core.completions, "No completions recorded on this day.")
            daySection("sessions", "Focus sessions", core.sessions, "No focus sessions recorded on this day.",
                "Sessions are listed on their start date. Elapsed duration includes pauses.")
            daySection("work", "Work", core.work, "No work records saved on this day.")
            daySection("recall", "Recall", core.recall, "No Recall activity recorded on this day.")
        } else if (!loading && error == null) item(key = "core-unavailable") {
            GrowthCard { Text("Saved activity is unavailable. Return to the calendar and open this day again.",
                color = EmberColors.Muted) }
        }
        // The parent owns usage loading, errors and source permissions independently of core activity.
        item(key = "usage") { usageContent() }
    }
}

private fun LazyListScope.daySection(
    key: String,
    title: String,
    entries: List<DayEntry>,
    emptyText: String,
    note: String? = null,
) {
    item(key = "$key:heading") {
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("$title (${entries.size})", style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() })
            if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium, color = EmberColors.Muted)
        }
    }
    if (entries.isEmpty()) item(key = "$key:empty") {
        Text(emptyText, color = EmberColors.Muted, style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(bottom = 4.dp))
    }
    items(entries, key = { "$key:${it.id}" }) { entry ->
        GrowthCard {
            Text(entry.title, style = MaterialTheme.typography.titleMedium)
            if (entry.detail.isNotBlank()) Text(entry.detail, color = EmberColors.Muted,
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}
