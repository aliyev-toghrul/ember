package dev.toghrul.ember.ui

import android.Manifest
import android.app.ActivityManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.toghrul.ember.domain.*
import dev.toghrul.ember.reminders.*
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

@Composable
fun rememberAlertPermissionRequest(onResult: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onResult() }
    return {
        if(Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        else onResult()
    }
}

@Composable
fun DeliveryStatus(report: (String) -> Unit, request: () -> Unit) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val alerts = remember(refresh) { EmberNotifications(context) }
    val exact = remember(refresh) { AlarmScheduler(context).exactAllowed() }
    val restricted = remember(refresh) { Build.VERSION.SDK_INT >= 28 && context.getSystemService(ActivityManager::class.java).isBackgroundRestricted }
    fun open(intent: Intent) {
        try { context.startActivity(intent) } catch (_: android.content.ActivityNotFoundException) { report("Open Ember's notification settings from Android Settings.") }
    }
    Surface(color = EmberColors.Surface, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text("Notifications & timing", style = MaterialTheme.typography.titleLarge)
            Text(if(alerts.canPost()) "Notifications enabled" else "Notifications disabled", Modifier.padding(top = 12.dp))
            Text("Session alerts: ${if(alerts.channelEnabled(EmberNotifications.END_CHANNEL)) "enabled" else "disabled"}")
            Text("Task reminders: ${if(alerts.channelEnabled(EmberNotifications.REMINDER_CHANNEL)) "enabled" else "disabled"}")
            Text(if(exact) "Precise timing allowed" else "Approximate alerts · delivery may be delayed", color = if(exact) EmberColors.Muted else EmberColors.accent(0), modifier = Modifier.padding(top = 8.dp))
            if(restricted) Text("Background use is restricted by Android. Check battery settings if alerts are missed.", color = EmberColors.Muted, modifier = Modifier.padding(top = 8.dp))
            if(!alerts.canPost()) Button(onClick = request, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) { Text("Allow notifications") }
            OutlinedButton(onClick = {
                if(alerts.sendTestEndAlert()) report("Test alert sent. Sound and vibration follow your Android settings.")
                else report("Notifications are disabled. Enable them in Android Settings.")
            }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Send test alert") }
            Text("This checks posting and sound. Try a real session with the screen off to check background delivery.", color = EmberColors.Muted, style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }, modifier = Modifier.fillMaxWidth()) { Text("Notification settings") }
            if(Build.VERSION.SDK_INT >= 31 && !exact) TextButton(onClick = { open(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))) }, modifier = Modifier.fillMaxWidth()) { Text("Allow precise alerts") }
        }
    }
}

@Composable
fun TaskFocusSettings(task: TaskRecord, preferences: TaskPreferencesRecord, errorMessage: String?, requestAlerts: () -> Unit,
                      save: (Int, Int?, Boolean, (Boolean) -> Unit) -> Unit) {
    var expanded by rememberSaveable(task.id) { mutableStateOf(false) }
    var minutes by rememberSaveable(task.id,preferences.focusMinutes) { mutableStateOf(preferences.focusMinutes.toString()) }
    var enabled by rememberSaveable(task.id,preferences.reminderEnabled) { mutableStateOf(preferences.reminderEnabled) }
    var time by rememberSaveable(task.id,preferences.reminderMinuteOfDay) { mutableStateOf(preferences.reminderMinuteOfDay?.let { "%02d:%02d".format(java.util.Locale.ENGLISH,it/60,it%60) } ?: "20:00") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    LaunchedEffect(errorMessage) { if(errorMessage != null) saving = false }
    OutlinedButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Focus & reminders · ${preferences.focusMinutes} min") }
    if(expanded) Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        OutlinedTextField(minutes, { if(it.length <= 3 && it.all(Char::isDigit)) minutes = it }, label = { Text("Focus duration (minutes)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth(), enabled = !saving)
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Daily reminder (optional)", Modifier.weight(1f)); Switch(enabled, { enabled = it }, enabled = !saving)
        }
        if(enabled) {
            OutlinedTextField(time, { if(it.length <= 5) time = it }, label = { Text("Reminder time · HH:mm") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), enabled = !saving, supportingText = { Text("Your phone's local time. Sessions can start whenever you want.") })
            Text("One reminder, then one repeat after 15 minutes if you haven't started. Skip today from the notification.", color = EmberColors.Muted, style = MaterialTheme.typography.bodySmall)
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
        Button(enabled = !saving, onClick = {
            try {
                val duration = minutes.toIntOrNull() ?: throw IllegalArgumentException("Enter a duration from 1 to 180 minutes.")
                validateFocusMinutes(duration)
                val minute = if(enabled) {
                    require(Regex("[0-9]{2}:[0-9]{2}").matches(time)) { "Use HH:mm, for example 20:00." }
                    val parsed = try { LocalTime.parse(time, DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT)) }
                        catch (_: java.time.DateTimeException) { throw IllegalArgumentException("Enter a valid time, such as 20:00.") }
                    parsed.hour*60+parsed.minute
                } else preferences.reminderMinuteOfDay
                saving = true; error = null
                save(duration,minute,enabled) { success -> saving = false; if(success) { expanded = false; if(enabled) requestAlerts() } }
            } catch(e: IllegalArgumentException) { error = e.message }
        }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(if(saving) "Saving…" else "Save focus settings") }
    }
}
