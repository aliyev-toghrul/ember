package dev.toghrul.ember.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.toghrul.ember.domain.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal fun usageDuration(ms: Long): String = when {
    ms < 60_000 -> "<1m"
    ms < 3_600_000 -> "${ms / 60_000}m"
    else -> "${ms / 3_600_000}h ${(ms / 60_000) % 60}m"
}

@Composable
fun UsageSummary(state: UsagePanelState, onRefresh: () -> Unit, onSetup: () -> Unit, onOpenDay: (() -> Unit)? = null) {
    GrowthCard("This phone") {
        Text("Observed foreground time", style = MaterialTheme.typography.titleMedium)
        val data = state.payload
        if (data != null) {
            Text(if (data.observedForegroundMs > 0) usageDuration(data.observedForegroundMs)
                else if (state.phase == UsagePhase.EMPTY) "No foreground activity observed" else "No duration established",
                style = MaterialTheme.typography.headlineMedium)
            data.apps.take(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(row.label ?: row.packageName, Modifier.weight(1f))
                    Text(usageDuration(row.observedForegroundMs))
                }
            }
            if (state.phase == UsagePhase.PARTIAL) Text("Partial reading · some activity is unknown", color = EmberColors.Muted)
            fun stamp(ms: Long) = DateTimeFormatter.ofPattern("MMM d, HH:mm:ss").format(Instant.ofEpochMilli(ms).atZone(ZoneId.of(state.request.zoneId)))
            data.coverage.lastSuccessfulReadAtMs?.let { Text("Last read ${stamp(it)}", color = EmberColors.Muted) }
            data.coverage.retainedFromMs?.let { Text("Reading period starts ${stamp(it)}", color = EmberColors.Muted) }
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
        }, color = EmberColors.Muted)
        if(state.problem?.code == UsageProblemCode.SETTINGS_UNAVAILABLE) Text("Android Usage Access settings could not be opened.")
        if(state.problem?.code == UsageProblemCode.STORE_FAILED) Text("Could not save collection settings. Try again.")
        if(state.refresh == UsageRefresh.RUNNING) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(state.access == UsageAccess.OFF || state.access == UsageAccess.NEEDS_ACCESS)
            TextButton(onClick = onSetup) { Text("Set up usage") }
        else TextButton(onClick = onRefresh, enabled = state.refresh != UsageRefresh.RUNNING) { Text("Refresh usage") }
        if(onOpenDay != null) TextButton(onClick = onOpenDay) { Text("Day details") }
    }
}
