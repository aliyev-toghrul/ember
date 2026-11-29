package dev.toghrul.ember.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.BuildConfig
import dev.toghrul.ember.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
fun Settings(state: EmberState, model: EmberViewModel, back: () -> Unit, openTask: (String) -> Unit, usage: UsageViewModel? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val requestAlerts = rememberAlertPermissionRequest { model.resume() }
    var pendingImport by remember { mutableStateOf<String?>(null) }
    var connecting by remember { mutableStateOf(false) }
    // The access token is short-lived and only passed to one sync call; it is never stored.
    val tasksConsent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        connecting = false
        val token = runCatching { Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(result.data).accessToken }.getOrNull()
        if (token != null) model.syncGoogleTasks(token) else model.reportError("Google Tasks was not connected.")
    }
    fun connectGoogleTasks() {
        connecting = true
        val request = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(GoogleTasksApiClient.READONLY_SCOPE))).build()
        Identity.getAuthorizationClient(context).authorize(request)
            .addOnSuccessListener { auth ->
                val pending = auth.pendingIntent
                if (auth.hasResolution() && pending != null) tasksConsent.launch(IntentSenderRequest.Builder(pending.intentSender).build())
                else { connecting = false; auth.accessToken?.let(model::syncGoogleTasks) ?: model.reportError("Google Tasks was not connected.") }
            }
            .addOnFailureListener { connecting = false; model.reportError("Google sign-in is not available on this device.") }
    }
    var anonymizeArchive by remember { mutableStateOf(false) }
    var pendingArchiveFormat by remember { mutableStateOf("json") }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleteConfirmInput by remember { mutableStateOf("") }
    val archiveExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        if (uri != null) model.exportFullArchive(pendingArchiveFormat, anonymizeArchive) { text ->
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(text) }
                            ?: throw java.io.IOException("No output stream")
                    }
                    model.reportError("Full archive (${pendingArchiveFormat.uppercase()}) exported.")
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { model.reportError("Couldn't write this archive. Try another location.") }
            }
        }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) model.exportBackup { text ->
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(text) }
                            ?: throw java.io.IOException("No output stream")
                    }
                    model.reportError("Backup exported.")
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { model.reportError("Couldn't write this backup. Try another location.") }
            }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                        val output = ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            total += n
                            require(total <= BackupCodec.MAX_BYTES) { "Backup exceeds the 8 MB limit." }
                            output.write(buffer, 0, n)
                        }
                        output.toByteArray()
                    } ?: throw java.io.IOException("No input stream")
                    bytes.toString(Charsets.UTF_8).also { BackupCodec.decode(it) }
                }
                pendingImport = text
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                model.reportError(if (e is IllegalArgumentException) e.message ?: "This backup is invalid." else "Couldn't read this backup. Try another file.")
            }
        }
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenHeader("Your Ember", "Built for Toghrul", back = back) }
        item {
            GlowCard(Hue.Neutral, Modifier.fillMaxWidth(), title = "Backup", icon = Lucide.Download, strength = 0.7f) {
                Text("Your data stays with you", style = MaterialTheme.typography.titleLarge)
                Text("This backup covers habits, focus, work, reading and Recall. Usage history is not included. Export before changing phones or uninstalling.",
                    color = EmberColors.Secondary)
                PillButton("Export backup", { exporter.launch("ember-${state.today}.json") }, Modifier.fillMaxWidth(), icon = Lucide.Download, filled = true)
                PillButton("Restore backup", { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, Modifier.fillMaxWidth(), icon = Lucide.Upload)
            }
        }
        if (usage != null) item { UsageSettings(usage) }
        item {
            val sync = state.syncStates.firstOrNull { it.provider == GOOGLE_TASKS_PROVIDER }
            val gtaskCount = state.tasks.count { it.sourceProvider == dev.toghrul.ember.domain.TaskSourceProvider.GOOGLE_TASKS }
            PlainCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Lucide.RefreshCw, null, Modifier.size(16.dp), tint = EmberColors.Secondary)
                    Text("Google Tasks (read-only)", style = MaterialTheme.typography.titleSmall, color = EmberColors.Secondary)
                }
                Meta("Status: ${sync?.lastStatus?.let { if (it == "NO_CREDENTIALS") "Not connected" else it } ?: "Not connected"} · ${state.googleTaskLists.size} lists · $gtaskCount cached tasks")
                if (sync?.lastError != null) {
                    Text(sync.lastError, color = EmberColors.Gold, style = MaterialTheme.typography.bodySmall)
                }
                PillButton(
                    label = if (connecting) "Connecting…" else if (sync?.lastStatus == "OK" || sync?.lastStatus == "NOT_MODIFIED") "Sync Google Tasks now" else "Connect Google Tasks",
                    onClick = ::connectGoogleTasks,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Lucide.RefreshCw,
                    enabled = !connecting,
                )
                Meta("Read-only. Ember never changes your Google Tasks.")
            }
        }
        item {
            PlainCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Lucide.Layers, null, Modifier.size(16.dp), tint = EmberColors.Secondary)
                    Text("Full research archive & deletion", style = MaterialTheme.typography.titleSmall, color = EmberColors.Secondary)
                }
                Text(
                    "Exports all tables including phone usage (no OAuth secrets). Deletion permanently clears all local records.",
                    color = EmberColors.Secondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Anonymize app package names", modifier = Modifier.weight(1f))
                    Switch(checked = anonymizeArchive, onCheckedChange = { anonymizeArchive = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(
                        label = "Export JSON",
                        onClick = {
                            pendingArchiveFormat = "json"
                            archiveExporter.launch("ember-archive-${state.today}.json")
                        },
                        modifier = Modifier.weight(1f),
                        icon = Lucide.Download,
                    )
                    PillButton(
                        label = "Export CSV",
                        onClick = {
                            pendingArchiveFormat = "csv"
                            archiveExporter.launch("ember-archive-${state.today}.csv")
                        },
                        modifier = Modifier.weight(1f),
                        icon = Lucide.Download,
                    )
                }
                PillButton(
                    label = "Delete all local data",
                    onClick = { deleteConfirmInput = ""; showDeleteDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Lucide.Trash,
                    destructive = true,
                )
            }
        }
        item { DeliveryStatus(model::reportError, requestAlerts) }
        item {
            SectionTitle("Archived tasks", "${state.tasks.count { it.archived }} saved")
            Text("Archiving keeps your history. Restoring a task resumes daily tracking without adding missed days.", color = EmberColors.Muted, style = MaterialTheme.typography.bodyMedium)
        }
        val archived = state.tasks.filter { it.archived }
        if (archived.isEmpty()) item { Meta("No archived tasks", Modifier.padding(vertical = 8.dp)) }
        items(archived, key = { it.id }) { task ->
            PlainCard(Modifier.fillMaxWidth(), onClick = { openTask(task.id) }) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(task.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    PillButton("Restore task", { model.archive(task.id, false) }, icon = Lucide.RotateCcw)
                }
            }
        }
        item {
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = EmberColors.Border)
            Text("Ember ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
            Meta("A little progress, every day · Offline · No account · No telemetry", Modifier.padding(top = 4.dp))
        }
    }
    if (pendingImport != null) AlertDialog(onDismissRequest = { pendingImport = null }, title = { Text("Replace your saved data?") },
        text = { Text("This replaces current tasks, sessions, notebook notes and history. Saved usage stays separate. Imported timers stop and reminders stay off until you enable them. Export your current data first to keep it.") },
        confirmButton = { PillButton("Replace and restore", { val text = pendingImport!!; pendingImport = null; model.importBackup(text) }, filled = true) },
        dismissButton = { PillButton("Cancel", { pendingImport = null }) })
    if (showDeleteDialog) AlertDialog(
        onDismissRequest = { showDeleteDialog = false },
        title = { Text("Delete all local Ember data?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("This permanently wipes all tasks, sessions, intervals, analytics history, and phone usage stored in this app. Type ${DataLifecycleManager.DELETE_CONFIRMATION_TOKEN} to confirm.")
                OutlinedTextField(
                    value = deleteConfirmInput,
                    onValueChange = { deleteConfirmInput = it },
                    singleLine = true,
                    label = { Text("Confirmation phrase") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            PillButton(
                label = "Delete everything",
                onClick = {
                    val token = deleteConfirmInput.trim()
                    showDeleteDialog = false
                    model.deleteAllUserData(token) {}
                },
                enabled = deleteConfirmInput.trim() == DataLifecycleManager.DELETE_CONFIRMATION_TOKEN,
                filled = true,
                destructive = true,
            )
        },
        dismissButton = { PillButton("Cancel", { showDeleteDialog = false }) },
    )
}
