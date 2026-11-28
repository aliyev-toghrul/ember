package dev.toghrul.ember.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import dev.toghrul.ember.data.FocusAppearancePreferences
import dev.toghrul.ember.ui.focus.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.toghrul.ember.data.SessionCommand
import dev.toghrul.ember.data.CheckInValues
import dev.toghrul.ember.domain.*
import dev.toghrul.ember.reminders.formatTimer

/** Countdowns show time left; stopwatches and ended sessions show recorded time. */
private fun shownMillis(session: SessionRecord, now: ClockReading) =
    if(session.timingMode == TimingMode.COUNTDOWN && session.activeSlot != null) remainingMillis(session, now) else elapsedMillis(session, now)

@Composable
fun FocusStrip(session: SessionRecord, task: TaskRecord, now: ClockReading, open: () -> Unit, toggle: () -> Unit) {
    Surface(onClick = open, color = EmberColors.Surface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(task.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                Text(if(session.status == SessionStatus.FINISHED) "Finished · Tap to review" else "${if(session.kind == SessionKind.BREAK) "Break" else "Focus"} · ${formatTimer(shownMillis(session, now))}", color = EmberColors.accent(task.accent), fontFamily = FontFamily.Monospace)
            }
            if(session.activeSlot != null) TextButton(onClick = toggle) { Text(if(session.status == SessionStatus.PAUSED) "Resume" else "Pause") }
            else TextButton(onClick = open) { Text("Review") }
        }
    }
}

@Composable
fun FocusScreen(session: SessionRecord, task: TaskRecord, now: ClockReading, errorMessage: String?, back: () -> Unit,
                command: (SessionCommand, (Boolean) -> Unit) -> Unit, startBreak: () -> Unit, startFocus: () -> Unit,
                nextStepControls: (@Composable () -> Unit)? = null,
                workContext: WorkRecord? = null, captureWork: (() -> Unit)? = null) {
    val context = LocalContext.current
    val appearance = remember(context) { FocusAppearancePreferences(context) }
    var night by remember { mutableStateOf(appearance.isNight()) }
    val motionEnabled = rememberFocusMotionEnabled()
    var title by rememberSaveable(session.id) { mutableStateOf(session.title) }
    var note by rememberSaveable(session.id) { mutableStateOf(session.note) }
    var baseTitle by rememberSaveable(session.id) { mutableStateOf(session.title) }
    var baseNote by rememberSaveable(session.id) { mutableStateOf(session.note) }
    val staleNote = baseTitle != session.title || baseNote != session.note
    var saving by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    var confirmCancel by remember { mutableStateOf(false) }
    val editable = session.kind == SessionKind.FOCUS && !session.reviewed && (session.activeSlot != null || session.status == SessionStatus.FINISHED)
    val dirty = editable && (title != session.title || note != session.note)
    val finished = session.status == SessionStatus.FINISHED
    val accent = EmberColors.accent(task.accent)
    val stopwatch = session.timingMode == TimingMode.OPEN_STOPWATCH
    var showCheckIn by rememberSaveable(session.id) { mutableStateOf(false) }
    var checkIn by remember(session.id, session.generation) { mutableStateOf(CheckInValues.of(session)) }
    LaunchedEffect(errorMessage) { if(errorMessage != null) saving = false }
    fun guard(action: () -> Unit) { if(dirty) pending = action else action() }
    fun save(after: () -> Unit = {}) {
        saving = true
        command(SessionCommand.SaveNote(session.id, title, note, baseTitle, baseNote)) { success -> saving = false; if(success) { baseTitle = title; baseNote = note; after() } }
    }
    BackHandler { if(!saving) guard(back) }
    Box(Modifier.fillMaxSize()) {
        FocusBackdrop(isNight = night, motionEnabled = motionEnabled)
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp)) {
            ScreenHeader(if(session.kind == SessionKind.BREAK) "Take a breath" else "Your focus", back = { if(!saving) guard(back) })
            FocusAtmosphereToggle(
                isNight = night,
                onNightChange = { night = it; appearance.setNight(it) },
                motionEnabled = motionEnabled,
                modifier = Modifier.align(Alignment.CenterHorizontally).widthIn(max = 260.dp).fillMaxWidth(),
            )
            Text(task.name, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 20.dp))
            Text(when(session.status) {
                SessionStatus.RUNNING -> if(session.kind == SessionKind.BREAK) "Rest now. Start again when you're ready." else "One task. Room to think."
                SessionStatus.PAUSED -> "Paused. Your time is saved."
                SessionStatus.FINISHED -> "Session saved. You choose what comes next."
                else -> "Your work and saved notes stay in history."
            }, color = EmberColors.Muted, modifier = Modifier.padding(top = 8.dp))
            if(workContext != null && (workContext.firstStep.isNotBlank() || workContext.expectedResult.isNotBlank())) {
                Spacer(Modifier.height(16.dp))
                GrowthCard("This session") {
                    if(workContext.firstStep.isNotBlank()) Text("First step: ${workContext.firstStep}")
                    if(workContext.expectedResult.isNotBlank()) Text("Expected: ${workContext.expectedResult}", color = EmberColors.Muted)
                }
            }
            Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if(LocalDensity.current.fontScale < 1.5f) Flame(Modifier.size(56.dp))
                Box(Modifier.padding(top = 12.dp).fillMaxWidth().widthIn(max = 280.dp), contentAlignment = Alignment.Center) {
                    // The ring shows real countdown progress only; a stopwatch has no target to fill toward.
                    if(!stopwatch && session.activeSlot != null && session.durationMs > 0 && LocalDensity.current.fontScale <= 1.3f) {
                        CircularProgressIndicator(progress = { elapsedMillis(session, now).toFloat() / session.durationMs }, modifier = Modifier.size(260.dp),
                            color = accent, trackColor = EmberColors.Border, strokeWidth = 8.dp)
                    }
                    Text(formatTimer(shownMillis(session, now)), color = accent, fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                        fontSize = if(LocalDensity.current.fontScale > 1.3f) 42.sp else 56.sp, fontWeight = FontWeight.Medium)
                }
                Text(when {
                    session.activeSlot == null -> "${enumLabel(session.status)} · recorded time"
                    stopwatch -> "${enumLabel(session.status)} · elapsed"
                    else -> "${enumLabel(session.status)} · remaining"
                }, color = EmberColors.Muted, modifier = Modifier.padding(top = 8.dp))
            }
            if(session.activeSlot != null) {
                FocusActionButton(
                    paused = session.status == SessionStatus.PAUSED,
                    onToggle = { command(if(session.status == SessionStatus.PAUSED) SessionCommand.Resume(session.id,session.generation) else SessionCommand.Pause(session.id,session.generation)) {} },
                    enabled = !saving,
                    motionEnabled = motionEnabled,
                    modifier = Modifier.fillMaxWidth(),
                )
                if(session.kind == SessionKind.FOCUS) {
                    if(session.status == SessionStatus.RUNNING) OutlinedButton(onClick = { command(SessionCommand.Pause(session.id,session.generation,interrupted = true)) {} },
                        enabled = !saving, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Pause as interruption") }
                    OutlinedButton(onClick = { guard { command(SessionCommand.Finish(session.id,session.generation)) {} } },
                        enabled = !saving, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp)) { Text("Finish session") }
                }
                TextButton(onClick = { guard { confirmCancel = true } }, enabled = !saving, modifier = Modifier.fillMaxWidth()) { Text("Cancel session") }
            }
            if(session.kind == SessionKind.FOCUS && !task.archived && captureWork != null) {
                if(session.activeSlot != null) OutlinedButton(onClick = { guard {
                    command(SessionCommand.Cancel(session.id,session.generation)) { success -> if(success) captureWork() }
                } }, enabled = !saving, modifier = Modifier.fillMaxWidth()) { Text("Stop and save work") }
                else Button(onClick = { guard(captureWork) }, enabled = !saving, modifier = Modifier.fillMaxWidth()) { Text("Save work / return point") }
            }
            if(editable && !task.archived) {
                TextButton(onClick = { showCheckIn = !showCheckIn }, modifier = Modifier.fillMaxWidth()) { Text(if(showCheckIn) "Hide check-in" else "Check-in (optional)") }
                if(showCheckIn) CheckInEditor(checkIn, { next -> checkIn = next; command(SessionCommand.CheckIn(session.id, next)) {} }, enabled = !saving)
            } else if(session.kind == SessionKind.FOCUS && session.activeSlot == null) {
                SectionTitle("Check-in")
                Text(checkInSummary(session), color = EmberColors.Muted)
            }
            if (session.kind == SessionKind.FOCUS && !session.reviewed && (session.activeSlot != null || finished)) nextStepControls?.invoke()
            if(editable) {
                SectionTitle("Notebook", "Optional")
                if(staleNote) {
                    Text("This note changed elsewhere. Reload it before saving your draft.", color = EmberColors.Gold)
                    TextButton(onClick = { title = session.title; note = session.note; baseTitle = session.title; baseNote = session.note }) { Text("Reload saved note") }
                }
                Text("Saved with this task. Add a topic now and return to it later.", color = EmberColors.Muted, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(title, { if(it.length <= 120) title = it }, label = { Text("Topic title (optional)") },
                    placeholder = { Text("Gradient descent") }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), singleLine = true, enabled = !saving)
                OutlinedTextField(note, { if(it.length <= 2000) note = it }, label = { Text("Session note (optional)") },
                    placeholder = { Text("Learned…\nBlocked by…\nNext step…") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), minLines = 4, enabled = !saving,
                    supportingText = { Text("${note.length} / 2,000 · ${if(dirty) "Unsaved changes" else "Saved"}") })
                OutlinedButton(onClick = { save() }, enabled = dirty && !saving && !staleNote, modifier = Modifier.fillMaxWidth()) { Text(if(saving) "Saving…" else "Save to notebook") }
            } else if(session.title.isNotBlank() || session.note.isNotBlank()) {
                SectionTitle("Notebook")
                if(session.title.isNotBlank()) Text(session.title, style = MaterialTheme.typography.titleLarge)
                if(session.note.isNotBlank()) Text(session.note, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyLarge)
            }
            if(finished && !session.reviewed) {
                if(session.kind == SessionKind.FOCUS && !task.archived) {
                    Button(onClick = { guard { command(SessionCommand.Review(session.id,true)) { success -> if(success) back() } } }, enabled = !saving, modifier = Modifier.fillMaxWidth().padding(top = 20.dp).heightIn(min = 52.dp)) { Text("Complete task today") }
                    Text("This credits today once. The session alone doesn't change your streak.", color = EmberColors.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                }
                OutlinedButton(onClick = { guard { command(SessionCommand.Review(session.id,false)) { success -> if(success) back() } } }, enabled = !saving, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(if(session.kind == SessionKind.BREAK) "Close break" else "Close without check-in") }
            }
            if(finished && session.kind == SessionKind.FOCUS && !task.archived) {
                TextButton(onClick = { guard { startBreak() } }, enabled = !saving, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Take a 10-minute break") }
            }
            if(finished && session.kind == SessionKind.BREAK && !task.archived) {
                Button(onClick = startFocus, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Start another focus session") }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
    if(confirmCancel) AlertDialog(onDismissRequest = { confirmCancel = false }, title = { Text("Cancel this session?") },
        text = { Text("Elapsed work and saved notebook notes stay in history. No streak credit is added.") },
        confirmButton = { TextButton(onClick = { confirmCancel = false; command(SessionCommand.Cancel(session.id,session.generation)) { success -> if(success) back() } }) { Text("Cancel session") } },
        dismissButton = { TextButton(onClick = { confirmCancel = false }) { Text("Keep working") } })
    if(pending != null) AlertDialog(onDismissRequest = { if(!saving) pending = null }, title = { Text("Save your notebook changes?") },
        text = { Text("Your title and note have unsaved changes.") },
        confirmButton = { TextButton(enabled = !saving && !staleNote,onClick = { val next = pending!!; save { pending = null; next() } }) { Text(if(saving) "Saving…" else "Save and continue") } },
        dismissButton = { Column { TextButton(enabled = !saving,onClick = { pending = null }) { Text("Keep editing") }; TextButton(enabled = !saving,onClick = { val next = pending!!; title = session.title; note = session.note; baseTitle = session.title; baseNote = session.note; pending = null; next() }) { Text("Discard changes") } } })
}
