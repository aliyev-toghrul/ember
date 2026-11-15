package dev.toghrul.ember.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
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
    GrowthCard("Phone activity") {
        Text("Optional, local activity history",style=MaterialTheme.typography.titleMedium)
        Text("Read Android foreground activity since you enable collection. Estimates may miss history or overlap across windows; they do not measure attention. Habits and focus work without permission.")
        Text("Ember keeps the last 30 days and removes older history when it runs. History survives closing Ember; stopping collection keeps it. Collection runs in the background roughly every 15 minutes while enabled and allowed. Android may delay it; opening Ember catches up within readable history. No cloud transfer.",color=EmberColors.Muted)
        Text(if(enabled) "Collection enabled · ${if(state.access==UsageAccess.GRANTED) "Android access allowed" else "Android access unavailable"}" else "Collection is off")
        if(!enabled) Button(onClick={model.setEnabled(true){if(!openUsageAccess(context)) model.settingsUnavailable()}}) {Text("Enable collection")}
        else TextButton(onClick={model.setEnabled(false)}) {Text("Stop collection")}
        TextButton(onClick={if(!openUsageAccess(context)) model.settingsUnavailable()}) {Text("Manage Usage Access")}
        if(state.problem?.code==UsageProblemCode.SETTINGS_UNAVAILABLE) Text("Android Usage Access settings could not be opened.")
        if(state.problem?.code==UsageProblemCode.STORE_FAILED) Text("Couldn't load or save activity history. Try again.")
        backgroundProblem?.let {Text(it)}
        Text("Activity history stays on this phone and is not included in your habit/focus backup.",color=EmberColors.Muted)
        TextButton(onClick={confirmClear=true}) {Text("Delete collected usage")}
    }
    if(confirmClear) AlertDialog(onDismissRequest={confirmClear=false},title={Text("Delete collected usage?")},
        text={Text("This deletes Ember's saved usage history and leaves collection off. Habits, focus and Android's own history are preserved.")},
        confirmButton={TextButton(onClick={confirmClear=false;model.clear()}){Text("Delete and stop")}},
        dismissButton={TextButton(onClick={confirmClear=false}){Text("Cancel")}})
}
