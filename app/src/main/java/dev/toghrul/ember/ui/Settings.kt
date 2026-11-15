package dev.toghrul.ember.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), contentPadding = PaddingValues(top = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenHeader("Your Ember", "Built for Toghrul", back = back) }
        item {
            Surface(color = EmberColors.Surface, shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(20.dp)) {
                    Text("Your data stays with you.", style = MaterialTheme.typography.titleLarge)
                    Text("This backup covers habits, focus, work and Recall. Usage history is not included. Export before changing phones or uninstalling.",
                        Modifier.padding(top = 8.dp, bottom = 16.dp), color = EmberColors.Muted)
                    Button(onClick = { exporter.launch("ember-${state.today}.json") }, modifier = Modifier.fillMaxWidth()) { Text("Export backup") }
                    OutlinedButton(onClick = { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, modifier = Modifier.fillMaxWidth()) { Text("Restore backup") }
                }
            }
        }
        if (usage != null) item { UsageSettings(usage) }
        item { DeliveryStatus(model::reportError, requestAlerts) }
        item {
            SectionTitle("Archived tasks", "${state.tasks.count { it.archived }} saved")
            Text("Archiving keeps your history. Restoring a task resumes daily tracking without adding missed days.", color = EmberColors.Muted, style = MaterialTheme.typography.bodyMedium)
        }
        val archived = state.tasks.filter { it.archived }
        if (archived.isEmpty()) item { Text("No archived tasks.", Modifier.padding(vertical = 12.dp), color = EmberColors.Muted) }
        items(archived, key = { it.id }) { task ->
            Card(onClick = { openTask(task.id) }, colors = CardDefaults.cardColors(containerColor = EmberColors.Surface), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(task.name, style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { model.archive(task.id, false) }) { Text("Restore task") }
                }
            }
        }
        item {
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Text("Ember ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
            Text("A little progress, every day.", Modifier.padding(top = 4.dp), color = EmberColors.Muted)
            Text("Offline • No account • No analytics", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyMedium, color = EmberColors.Muted)
        }
    }
    if (pendingImport != null) AlertDialog(onDismissRequest = { pendingImport = null }, title = { Text("Replace your saved data?") },
        text = { Text("This replaces current tasks, sessions, notebook notes and history. Saved usage stays separate. Imported timers stop and reminders stay off until you enable them. Export your current data first to keep it.") },
        confirmButton = { TextButton(onClick = { val text = pendingImport!!; pendingImport = null; model.importBackup(text) }) { Text("Replace and restore") } },
        dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Cancel") } })
}
