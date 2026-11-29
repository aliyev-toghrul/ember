package dev.toghrul.ember.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.domain.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal fun usageDuration(ms: Long): String = when {
    ms < 60_000 -> "<1m"
    ms < 3_600_000 -> "${ms / 60_000}m"
    else -> "${ms / 3_600_000}h ${(ms / 60_000) % 60}m"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UsageSummary(state: UsagePanelState, onRefresh: () -> Unit, onSetup: () -> Unit, onOpenDay: (() -> Unit)? = null) {
    PlainCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Lucide.Smartphone, null, Modifier.size(16.dp), tint = EmberColors.Secondary)
            Text("This phone", style = MaterialTheme.typography.titleSmall, color = EmberColors.Secondary)
        }
        Text("Observed foreground time", style = MaterialTheme.typography.titleMedium)
        val data = state.payload
        if (data != null) {
            Figure(if (data.observedForegroundMs > 0) usageDuration(data.observedForegroundMs)
                else if (state.phase == UsagePhase.EMPTY) "No foreground activity observed" else "No duration established",
                style = MaterialTheme.typography.headlineMedium)
            data.apps.take(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(row.label ?: row.packageName, Modifier.weight(1f), color = EmberColors.Secondary)
                    Meta(usageDuration(row.observedForegroundMs), color = EmberColors.Text)
                }
            }
            if (state.phase == UsagePhase.PARTIAL) Meta("Partial reading · some activity is unknown", color = EmberColors.Gold)
            fun stamp(ms: Long) = DateTimeFormatter.ofPattern("MMM d, HH:mm:ss").format(Instant.ofEpochMilli(ms).atZone(ZoneId.of(state.request.zoneId)))
            data.coverage.lastSuccessfulReadAtMs?.let { Meta("Last read ${stamp(it)}") }
            data.coverage.retainedFromMs?.let { Meta("Reading period starts ${stamp(it)}") }
        }
        Text(when (state.access) {
            UsageAccess.OFF -> "Collection is off. Habits and focus work independently."
            UsageAccess.NEEDS_ACCESS -> "Android Usage Access is required for new readings."
            UsageAccess.USER_STORAGE_LOCKED -> "Unlock Android user storage to read activity."
            UsageAccess.UNSUPPORTED -> "Activity readings are unavailable on this device."
            UsageAccess.GRANTED -> when {
                state.refresh == UsageRefresh.FAILED -> "Could not refresh. Any previous reading is retained."
                state.phase == UsagePhase.LOADING -> "Reading Android activity…"
                data == null -> "No reading yet. Refresh after spending time in an app."
                else -> "Android estimate; overlapping app intervals count once. It does not measure attention."
            }
        }, color = EmberColors.Muted, style = MaterialTheme.typography.bodySmall)
        if(state.problem?.code == UsageProblemCode.SETTINGS_UNAVAILABLE) Text("Android Usage Access settings could not be opened.", color = EmberColors.Error)
        if(state.problem?.code == UsageProblemCode.STORE_FAILED) Text("Could not save collection settings. Try again.", color = EmberColors.Error)
        if(state.refresh == UsageRefresh.RUNNING) LinearProgressIndicator(Modifier.fillMaxWidth())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if(state.access == UsageAccess.OFF || state.access == UsageAccess.NEEDS_ACCESS)
                PillButton("Set up usage", onSetup, icon = Lucide.Settings)
            else PillButton("Refresh usage", onRefresh, icon = Lucide.RefreshCw, enabled = state.refresh != UsageRefresh.RUNNING)
            if(onOpenDay != null) PillButton("Day details", onOpenDay, icon = Lucide.ChevronRight)
        }
    }
}
