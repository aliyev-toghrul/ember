package dev.toghrul.ember.ui

import androidx.compose.foundation.clickable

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
    val hue = if(session.kind == SessionKind.BREAK) Hue.Streak else Hue.Focus
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).glow(hue, 0.8f).clickable(onClick = open)
        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(task.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            Meta(if(session.status == SessionStatus.FINISHED) "Finished · tap to review" else "${if(session.kind == SessionKind.BREAK) "Break" else "Focus"} · ${formatTimer(shownMillis(session, now))}", color = EmberColors.Secondary)
        }
        if(session.activeSlot != null) RoundIcon(if(session.status == SessionStatus.PAUSED) Lucide.Play else Lucide.Pause, if(session.status == SessionStatus.PAUSED) "Resume" else "Pause", toggle, filled = true)
        else PillButton("Review", open, icon = Lucide.ChevronRight, filled = true)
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
            val hue = if(session.kind == SessionKind.BREAK) Hue.Streak else Hue.Focus
            val large = LocalDensity.current.fontScale <= 1.3f
            GlowCard(hue, Modifier.fillMaxWidth().padding(vertical = 20.dp), title = if(session.kind == SessionKind.BREAK) "Break" else if(stopwatch) "Stopwatch" else "Countdown",
                icon = Lucide.Timer, trailing = { Meta(enumLabel(session.status)) }) {
                // The ring shows real countdown progress only; a stopwatch has no target to fill toward.
                val progress = if(!stopwatch && session.activeSlot != null && session.durationMs > 0) elapsedMillis(session, now).toFloat() / session.durationMs else 0f
                GlowRing(progress, hue, Modifier.fillMaxWidth().widthIn(max = 300.dp).aspectRatio(1f).align(Alignment.CenterHorizontally)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if(large) DotMatrix(formatTimer(shownMillis(session, now)), dot = 6.dp)
                        else Figure(formatTimer(shownMillis(session, now)), style = MaterialTheme.typography.displaySmall.copy(fontFamily = GeistMono))
                        Meta(when {
                            session.activeSlot == null -> "recorded time"
                            stopwatch -> "elapsed"
                            else -> "remaining"
                        }, Modifier.padding(top = 12.dp))
                    }
                }
            }
            if(session.activeSlot != null) {
                FocusActionButton(
                    paused = session.status == SessionStatus.PAUSED,
                    onToggle = { command(if(session.status == SessionStatus.PAUSED) SessionCommand.Resume(session.id,session.generation) else SessionCommand.Pause(session.id,session.generation)) {} },
                    enabled = !saving,
                    motionEnabled = motionEnabled,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if(session.kind == SessionKind.FOCUS) {
                        if(session.status == SessionStatus.RUNNING) PillButton(
                            label = "Pause as interruption",
                            onClick = { command(SessionCommand.Pause(session.id,session.generation,interrupted = true)) {} },
                            modifier = Modifier.fillMaxWidth(),
                            icon = Lucide.Pause,
                            enabled = !saving,
                        )
                        PillButton(
                            label = "Finish session",
                            onClick = { guard { command(SessionCommand.Finish(session.id,session.generation)) {} } },
                            modifier = Modifier.fillMaxWidth(),
                            icon = Lucide.Check,
                            enabled = !saving,
                        )
                    }
                    if(session.kind == SessionKind.FOCUS && !task.archived && captureWork != null) {
                        PillButton(
                            label = "Stop and save work",
                            onClick = { guard {
                                command(SessionCommand.Cancel(session.id,session.generation)) { success -> if(success) captureWork() }
                            } },
                            modifier = Modifier.fillMaxWidth(),
                            icon = Lucide.SquareCheck,
                            enabled = !saving,
                        )
                    }
                    PillButton(
                        label = "Cancel session",
                        onClick = { guard { confirmCancel = true } },
                        modifier = Modifier.fillMaxWidth(),
                        icon = Lucide.X,
                        enabled = !saving,
                        destructive = true,
                    )
                }
            } else if(session.kind == SessionKind.FOCUS && !task.archived && captureWork != null) {
                PillButton("Save work / return point", { guard(captureWork) }, Modifier.fillMaxWidth(), icon = Lucide.Check, filled = true, enabled = !saving)
            }
            if(editable && !task.archived) {
                Spacer(Modifier.height(10.dp))
                PillButton(if(showCheckIn) "Hide check-in" else "Check-in (optional)", { showCheckIn = !showCheckIn }, Modifier.fillMaxWidth(), icon = Lucide.SlidersHorizontal)
                if(showCheckIn) PlainCard(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    CheckInEditor(checkIn, { next -> checkIn = next; command(SessionCommand.CheckIn(session.id, next)) {} }, enabled = !saving)
                }
            } else if(session.kind == SessionKind.FOCUS && session.activeSlot == null) {
                SectionTitle("Check-in")
                PlainCard(Modifier.fillMaxWidth()) { Text(checkInSummary(session), color = EmberColors.Secondary, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")) }
            }
            if (session.kind == SessionKind.FOCUS && !session.reviewed && (session.activeSlot != null || finished)) nextStepControls?.invoke()
            if(editable) {
                SectionTitle("Notebook", "Optional")
                PlainCard(Modifier.fillMaxWidth()) {
                    if(staleNote) {
                        Text("This note changed elsewhere. Reload it before saving your draft.", color = EmberColors.Gold)
                        PillButton("Reload saved note", { title = session.title; note = session.note; baseTitle = session.title; baseNote = session.note }, icon = Lucide.RefreshCw)
                    }
                    Text("Saved with this task. Add a topic now and return to it later.", color = EmberColors.Muted, style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(title, { if(it.length <= 120) title = it }, label = { Text("Topic title (optional)") },
                        placeholder = { Text("Gradient descent") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !saving)
                    OutlinedTextField(note, { if(it.length <= 2000) note = it }, label = { Text("Session note (optional)") },
                        placeholder = { Text("Learned…\nBlocked by…\nNext step…") }, modifier = Modifier.fillMaxWidth(), minLines = 4, enabled = !saving,
                        supportingText = { Text("${note.length} / 2,000 · ${if(dirty) "Unsaved changes" else "Saved"}") })
                    PillButton(if(saving) "Saving…" else "Save to notebook", { save() }, Modifier.fillMaxWidth(), icon = Lucide.Check, enabled = dirty && !saving && !staleNote)
                }
            } else if(session.title.isNotBlank() || session.note.isNotBlank()) {
                SectionTitle("Notebook")
                PlainCard(Modifier.fillMaxWidth()) {
                    if(session.title.isNotBlank()) Text(session.title, style = MaterialTheme.typography.titleLarge)
                    if(session.note.isNotBlank()) Text(session.note, style = MaterialTheme.typography.bodyLarge, color = EmberColors.Secondary)
                }
            }
            if(finished && !session.reviewed) {
                Spacer(Modifier.height(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if(session.kind == SessionKind.FOCUS && !task.archived) {
                        val google = task.sourceProvider == dev.toghrul.ember.domain.TaskSourceProvider.GOOGLE_TASKS
                        PillButton(if (google) "Task done" else "Complete task today", { guard { command(SessionCommand.Review(session.id,true)) { success -> if(success) back() } } },
                            Modifier.fillMaxWidth(), icon = Lucide.Check, filled = true, enabled = !saving)
                        Meta(if (google) "Marks it completed in Ember and in Google Tasks."
                            else "This credits today once. The session alone doesn't change your streak.")
                    }
                    PillButton(if(session.kind == SessionKind.BREAK) "Close break" else "Close without check-in",
                        { guard { command(SessionCommand.Review(session.id,false)) { success -> if(success) back() } } },
                        Modifier.fillMaxWidth(), icon = Lucide.X, enabled = !saving)
                }
            }
            if(finished && session.kind == SessionKind.FOCUS && !task.archived) {
                Spacer(Modifier.height(8.dp))
                PillButton("Take a 10-minute break", { guard { startBreak() } }, Modifier.fillMaxWidth(), icon = Lucide.Coffee, enabled = !saving)
            }
            if(finished && session.kind == SessionKind.BREAK && !task.archived) {
                Spacer(Modifier.height(8.dp))
                PillButton("Start another focus session", startFocus, Modifier.fillMaxWidth(), icon = Lucide.Play, filled = true)
            }
            Spacer(Modifier.height(32.dp))
        }
    }
    if(confirmCancel) AlertDialog(onDismissRequest = { confirmCancel = false }, title = { Text("Cancel this session?") },
        text = { Text("Elapsed work and saved notebook notes stay in history. No streak credit is added.") },
        confirmButton = { PillButton("Cancel session", { confirmCancel = false; command(SessionCommand.Cancel(session.id,session.generation)) { success -> if(success) back() } }, filled = true, destructive = true) },
        dismissButton = { PillButton("Keep working", { confirmCancel = false }) })
    if(pending != null) AlertDialog(onDismissRequest = { if(!saving) pending = null }, title = { Text("Save your notebook changes?") },
        text = { Text("Your title and note have unsaved changes.") },
        confirmButton = { PillButton(if(saving) "Saving…" else "Save and continue", { val next = pending!!; save { pending = null; next() } }, enabled = !saving && !staleNote, filled = true) },
        dismissButton = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Keep editing", { pending = null }, enabled = !saving)
            PillButton("Discard changes", { val next = pending!!; title = session.title; note = session.note; baseTitle = session.title; baseNote = session.note; pending = null; next() }, enabled = !saving, destructive = true)
        } })
}
