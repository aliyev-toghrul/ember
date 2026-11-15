package dev.toghrul.ember.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import dev.toghrul.ember.data.UsageViewModel
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val scope=rememberCoroutineScope()
    var confirmClear by remember { mutableStateOf(false) }
    var chooseExport by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<ByteArray?>(null) }
    var exportBusy by remember { mutableStateOf(false) }
    var exportStatus by remember { mutableStateOf<String?>(null) }
    val exporter=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val bytes=pendingExport;pendingExport=null
        if(uri==null) exportBusy=false
        else if(bytes==null) {
            exportBusy=false;exportStatus="Export was interrupted. Please export again."
        } else scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri,"wt")?.use { it.write(bytes) }
                        ?: throw java.io.IOException("No output stream")
                }
                exportStatus="Phone activity exported."
            } catch(e:CancellationException) {throw e}
            catch(_:Exception) {exportStatus="Couldn't write the usage export. Try another location."}
            finally {exportBusy=false}
        }
    }
    val prepareExport:(Int)->Unit={days ->
        chooseExport=false;exportBusy=true;exportStatus=null
        scope.launch {
            try {
                pendingExport=model.exportUsage(days)
                exporter.launch("ember-usage-v1.json")
            } catch(e:CancellationException) {pendingExport=null;exportBusy=false;throw e}
            catch(e:Exception) {
                pendingExport=null;exportBusy=false
                exportStatus=if(e is IllegalArgumentException) e.message ?: "Couldn't prepare phone activity. Please try again." else "Couldn't prepare phone activity. Please try again."
            }
        }
    }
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
        Text("Usage is exported separately from habits, focus, work and Recall. Usage exports contain package names and activity times. Older Ember versions cannot read this format; core restore does not import it.",color=EmberColors.Muted)
        TextButton(enabled=!exportBusy,onClick={chooseExport=true}) {Text(if(exportBusy) "Exporting activity…" else "Export phone activity")}
        exportStatus?.let {Text(it)}
        TextButton(onClick={confirmClear=true}) {Text("Delete collected usage")}
    }
    if(chooseExport) AlertDialog(onDismissRequest={chooseExport=false},title={Text("Export phone activity")},
        text={Text("Choose the saved history to include. Missing periods and estimates remain marked in the file.")},
        confirmButton={TextButton(onClick={prepareExport(30)}){Text("Last 30 days")}},
        dismissButton={
            TextButton(onClick={prepareExport(1)}){Text("Last 24 hours")}
            TextButton(onClick={prepareExport(7)}){Text("Last 7 days")}
        })
    if(confirmClear) AlertDialog(onDismissRequest={confirmClear=false},title={Text("Delete collected usage?")},
        text={Text("This deletes Ember's saved usage history and leaves collection off. Habits, focus and Android's own history are preserved.")},
        confirmButton={TextButton(onClick={confirmClear=false;model.clear()}){Text("Delete and stop")}},
        dismissButton={TextButton(onClick={confirmClear=false}){Text("Cancel")}})
}
