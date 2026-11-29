package dev.toghrul.ember.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.data.UsageViewModel
import dev.toghrul.ember.domain.*

internal fun openUsageAccess(context: Context): Boolean = try {
    context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    true
} catch (_: ActivityNotFoundException) { false }
catch (_: SecurityException) { false }

@Composable
fun UsageSettings(model: UsageViewModel) {
    val state by model.state.collectAsState()
    val enabled by model.enabled.collectAsState()
    val backgroundProblem by model.backgroundProblem.collectAsState()
    val context=LocalContext.current
    var confirmClear by remember { mutableStateOf(false) }
    PlainCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Lucide.Smartphone, null, Modifier.size(16.dp), tint = EmberColors.Secondary)
            Text("Phone activity", style = MaterialTheme.typography.titleSmall, color = EmberColors.Secondary)
        }
        Text("Optional, local activity history", style = MaterialTheme.typography.titleMedium)
        Text("Read Android foreground activity since you enable collection. Estimates may miss history or overlap across windows; they do not measure attention. Habits and focus work without permission.",
            color = EmberColors.Secondary, style = MaterialTheme.typography.bodyMedium)
        Text("Ember keeps the last 30 days and removes older history when it runs. History survives closing Ember; stopping collection keeps it. Collection runs in the background roughly every 15 minutes while enabled and allowed. Android may delay it; opening Ember catches up within readable history. No cloud transfer.",
            color = EmberColors.Muted, style = MaterialTheme.typography.bodySmall)
        Meta(if(enabled) "Collection enabled · ${if(state.access==UsageAccess.GRANTED) "Android access allowed" else "Android access unavailable"}" else "Collection is off")
        if(!enabled) PillButton("Enable collection", { model.setEnabled(true) { if(!openUsageAccess(context)) model.settingsUnavailable() } },
            Modifier.fillMaxWidth(), icon = Lucide.Play, filled = true)
        else PillButton("Stop collection", { model.setEnabled(false) }, Modifier.fillMaxWidth(), icon = Lucide.X)
        PillButton("Manage Usage Access", { if(!openUsageAccess(context)) model.settingsUnavailable() },
            Modifier.fillMaxWidth(), icon = Lucide.ExternalLink)
        if(state.problem?.code==UsageProblemCode.SETTINGS_UNAVAILABLE) Text("Android Usage Access settings could not be opened.", color = EmberColors.Error)
        if(state.problem?.code==UsageProblemCode.STORE_FAILED) Text("Couldn't load or save activity history. Try again.", color = EmberColors.Error)
        backgroundProblem?.let { Text(it, color = EmberColors.Gold) }
        Meta("Activity history stays on this phone and is not included in your habit/focus backup.")
        PillButton("Delete collected usage", { confirmClear = true }, Modifier.fillMaxWidth(), icon = Lucide.Trash, destructive = true)
    }
    if(confirmClear) AlertDialog(onDismissRequest={confirmClear=false},title={Text("Delete collected usage?")},
        text={Text("This deletes Ember's saved usage history and leaves collection off. Habits, focus and Android's own history are preserved.")},
        confirmButton={PillButton("Delete and stop", { confirmClear = false; model.clear() }, filled = true, destructive = true)},
        dismissButton={PillButton("Cancel", { confirmClear = false })})
}
