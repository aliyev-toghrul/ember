package dev.toghrul.ember

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.toghrul.ember.data.*
import dev.toghrul.ember.domain.*
import dev.toghrul.ember.ui.*
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class MainActivity : ComponentActivity() {
    var launchIntent by mutableStateOf<Intent?>(null)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        launchIntent = intent
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT), navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT))
        setContent { EmberTheme { EmberApp(activity = this) } }
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); launchIntent = intent }
}

@Composable
fun EmberApp(model: EmberViewModel = viewModel(), activity: MainActivity? = null) {
    val usage: UsageViewModel = viewModel()
    val days:DayViewModel=viewModel()
    val monthState by days.month.collectAsStateWithLifecycle()
    val dayCore by days.core.collectAsStateWithLifecycle()
    val dayUsage by days.usage.collectAsStateWithLifecycle()
    val usageState by usage.state.collectAsStateWithLifecycle()
    val coreState by model.coreReadState.collectAsStateWithLifecycle()
    val state by model.state.collectAsStateWithLifecycle()
    val message by model.message.collectAsStateWithLifecycle()
    val syncingGoogleTasks by model.syncingGoogleTasks.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val syncGoogleTasksNow = rememberInteractiveGoogleTasksSync(model)
    var tab by rememberSaveable { mutableStateOf("dashboard") }
    var screen by rememberSaveable { mutableStateOf("root") }
    var calendarMonth by rememberSaveable {mutableStateOf(YearMonth.now().toString())}
    var calendarDay by rememberSaveable {mutableStateOf(LocalDate.now().toString())}
    var calendarDevice by rememberSaveable {mutableStateOf<String?>(null)}
    var dayBack by rememberSaveable {mutableStateOf("calendar")}
    val selectedMonth=runCatching {YearMonth.parse(calendarMonth)}.getOrElse {YearMonth.from(state.today)}
    val selectedDate=runCatching {LocalDate.parse(calendarDay)}.getOrElse {state.today}
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var newTaskCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var sessionId by rememberSaveable { mutableStateOf<String?>(null) }
    var workOriginPrompt by rememberSaveable { mutableStateOf<String?>(null) }
    var workTrail by rememberSaveable { mutableStateOf(listOf<String>()) }
    var workBack by rememberSaveable { mutableStateOf("root") }
    var promptId by rememberSaveable { mutableStateOf<String?>(null) }
    var recallBack by rememberSaveable { mutableStateOf("root") }
    var previousScreen by rememberSaveable { mutableStateOf("root") }
    var editorBack by rememberSaveable { mutableStateOf("root") }
    var focusBack by rememberSaveable { mutableStateOf("root") }
    var notebookBack by rememberSaveable { mutableStateOf("detail") }
    var conflictId by remember { mutableStateOf<String?>(null) }
    val saved = rememberSaveableStateHolder()
    val snackbar = remember { SnackbarHostState() }
    val selected = state.tasks.firstOrNull { it.id == selectedId }
    val active = state.sessions.firstOrNull { it.activeSlot != null }
    val stripSession = active ?: state.sessions.firstOrNull { it.status == SessionStatus.FINISHED && !it.reviewed }
    var now by remember { mutableStateOf(androidClock(context)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(active?.id, active?.status, lifecycle) {
        now = androidClock(context)
        if(active?.status == SessionStatus.RUNNING) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while(true) { now = androidClock(context); delay(1000) }
        }
    }
    LaunchedEffect(screen, active?.id) {
        if(screen == "focus" && sessionId == null && active != null) sessionId = active.id
    }
    LaunchedEffect(active?.id, active?.generation, now.elapsedMs) {
        if(active?.status == SessionStatus.RUNNING && active.timingMode == TimingMode.COUNTDOWN && remainingMillis(active,now) == 0L) model.session(SessionCommand.Expire(active.id,active.generation))
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { model.resume(); usage.onResume();days.onResume() }
    // Silent Google Tasks refresh: on open/resume, then about every 2 minutes while the app is on screen.
    // Keyed on "has synced before" because Room's first emission usually arrives after the first ON_RESUME.
    val googleSyncState = state.syncStates.firstOrNull { it.provider == GOOGLE_TASKS_PROVIDER }
    val latestGoogleSyncState by rememberUpdatedState(googleSyncState)
    val googleConnected = googleSyncState?.lastSyncAtMs != null
    LaunchedEffect(googleConnected, lifecycle) {
        if (!googleConnected) return@LaunchedEffect
        GoogleTasksSyncWorker.schedule(context) // keeps background sync scheduled for already-connected installs
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                if (!model.syncingGoogleTasks.value && shouldAutoSyncGoogleTasks(latestGoogleSyncState, System.currentTimeMillis()))
                    model.autoSyncGoogleTasks()
                delay(60_000L)
            }
        }
    }
    val googleTasksNeedsConsent by model.googleTasksNeedsConsent.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { usage.onPause();days.onPause() }
    LaunchedEffect(screen,calendarMonth,calendarDay,calendarDevice,state.today) {
        if(screen=="calendar" || screen=="day") days.open(selectedMonth,selectedDate,calendarDevice) else days.close()
    }
    LaunchedEffect(state.tasks,state.completions,state.sessions,state.growth.work,state.growth.attempts) {
        if(screen=="calendar" || screen=="day") days.refresh()
    }
    LaunchedEffect(state.today, screen, tab) { if(screen == "root" && tab == "dashboard") usage.refresh(false) }
    val requestAlerts = rememberAlertPermissionRequest { model.resume() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); model.clearMessage() } }
    fun back() {
        if(screen == "work" && workTrail.isNotEmpty()) { sessionId = workTrail.last(); workTrail = workTrail.dropLast(1); return }
        if(screen == "work" && workBack == "recallPractice") promptId = workOriginPrompt
        if(screen == "workEditor") saved.removeState("workEditor:$sessionId:$promptId")
        screen = when(screen) { "day"->dayBack;"calendar"->"root";"planner"->"root";"editor" -> editorBack; "detail" -> previousScreen; "focus" -> focusBack; "notebook" -> notebookBack; "prepare" -> "root"; "work" -> workBack; "workEditor" -> "work"; "recallEdit" -> recallBack; "recallPractice" -> "root"; else -> "root" } }
    fun openCalendar() {calendarMonth=YearMonth.from(state.today).toString();calendarDay=state.today.toString();screen="calendar"}
    fun openTodayDetails() {calendarMonth=YearMonth.from(state.today).toString();calendarDay=state.today.toString();dayBack="root";screen="day"}
    BackHandler(enabled = screen != "root" && screen != "focus") { back() }
    fun openTask(id: String) { if(screen != "detail") previousScreen = screen; selectedId = id; screen = "detail" }
    fun openSession(id: String) { if(screen != "focus") focusBack = screen; sessionId = id; screen = "focus" }
    fun openWork(id: String) {
        if(screen == "work") sessionId?.let { workTrail = workTrail + it }
        else { workTrail = emptyList(); workBack = screen; workOriginPrompt = if(screen == "recallPractice") promptId else null }
        sessionId = id; screen = "work"
    }
    fun prepare(id: String) { selectedId = id; screen = "prepare" }
    fun launch(command: SessionCommand, taskId: String) {
        if(command is SessionCommand.Start) requestAlerts()
        model.session(command) { result ->
            when(result) {
                is CommandResult.Conflict -> conflictId = result.activeId
                CommandResult.Applied -> {
                    val prepared = screen == "prepare"
                    if(prepared) saved.removeState("prepare:$taskId")
                    if(command is SessionCommand.LogManual) { screen = "root"; model.reportError("Work logged.") }
                    else { if(screen != "focus") focusBack = if(prepared) "root" else screen; sessionId = null; screen = "focus" }
                }
                CommandResult.Ignored -> Unit
                is CommandResult.Failed -> Unit
            }
        }
    }
    fun start(task: TaskRecord, isBreak: Boolean = false) {
        val minutes = state.preferences.firstOrNull { it.taskId == task.id }?.focusMinutes ?: DEFAULT_FOCUS_MINUTES
        launch(if(isBreak) SessionCommand.StartBreak(task.id) else SessionCommand.Start(task.id,minutes), task.id)
    }
    val incoming = activity?.launchIntent
    LaunchedEffect(incoming, state.loading) {
        if(incoming != null && !state.loading) {
            activity.launchIntent = null
            val request = consumeEmberLaunch(incoming) ?: return@LaunchedEffect
            val revision = request.revision
            val taskId = request.taskId
            val requestedSession = request.sessionId
            if(revision != null && taskId != null) {
                model.session(SessionCommand.StartReminder(taskId,revision,request.day.orEmpty())) { result ->
                    when(result) {
                        is CommandResult.Conflict -> { openSession(result.activeId) }
                        CommandResult.Applied -> { sessionId = null; focusBack = "root"; screen = "focus" }
                        CommandResult.Ignored -> { if(state.tasks.any { it.id == taskId }) openTask(taskId) }
                        is CommandResult.Failed -> Unit
                    }
                }
            } else if(requestedSession != null && state.sessions.any { it.id == requestedSession }) openSession(requestedSession)
            else if(taskId != null && state.tasks.any { it.id == taskId }) openTask(taskId)
        }
    }
    Scaffold(containerColor = EmberColors.Background, contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbar) }, bottomBar = {
            if(screen == "root") NavigationBar(containerColor = EmberColors.Background, tonalElevation = 0.dp) {
                val itemColors = NavigationBarItemDefaults.colors(selectedIconColor = EmberColors.Background, selectedTextColor = EmberColors.Text,
                    indicatorColor = EmberColors.Text, unselectedIconColor = EmberColors.Muted, unselectedTextColor = EmberColors.Muted)
                listOf(Triple("dashboard", "Today", Lucide.House), Triple("analytics", "Stats", Lucide.ChartColumn), Triple("reading", "Reading", Lucide.BookOpen),
                    Triple("progress", "Progress", Lucide.Target), Triple("recall", "Recall", Lucide.Brain)).forEach { (id, label, icon) ->
                    NavigationBarItem(selected = tab == id, onClick = { tab = id }, icon = { Icon(icon, null, Modifier.size(22.dp)) }, label = { Text(label) }, colors = itemColors)
                }
            }
        }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            val key = when(screen) {"calendar"->"calendar:$calendarMonth";"day"->"day:$calendarDay:$calendarDevice"; "root" -> "root:$tab"; "focus" -> focusRouteKey(sessionId,state.sessions); "work", "workEditor", "recallEdit" -> "$screen:$sessionId:$promptId"; "recallPractice" -> "$screen:$promptId"; else -> "$screen:${selectedId.orEmpty()}" }
            saved.SaveableStateProvider(key) {
                when(screen) {
                    "calendar"->CalendarScreen(selectedMonth,selectedDate,state.today,
                        monthState.data?.takeIf {it.month==selectedMonth && it.zoneId==ZoneId.systemDefault().id}?.markers.orEmpty(),
                        monthState.loading || (monthState.error==null && (monthState.data?.month!=selectedMonth || monthState.data?.zoneId!=ZoneId.systemDefault().id)),
                        monthState.error,
                        {next ->
                            if(next==selectedMonth) days.refresh() else {
                                calendarMonth=next.toString()
                                calendarDay=minOf(next.atDay(minOf(selectedDate.dayOfMonth,next.lengthOfMonth())),state.today).toString()
                            }
                        },{day->calendarDay=day.toString();dayBack="calendar";screen="day"},::back)
                    "day"-> {
                        val matching=dayCore.day==selectedDate && dayCore.zoneId==ZoneId.systemDefault().id
                        val usageMatches=dayUsage.request.day==selectedDate && dayUsage.request.zoneId==ZoneId.systemDefault().id &&
                            (calendarDevice==null || calendarDevice==dayUsage.request.deviceId)
                        val visibleUsage=if(usageMatches) dayUsage else DayUsageState(dayUsage.request.copy(day=selectedDate,
                            zoneId=ZoneId.systemDefault().id,deviceId=calendarDevice ?: dayUsage.request.deviceId),dayUsage.sources)
                        DayDetailScreen(selectedDate,ZoneId.systemDefault().id,dayCore.data.takeIf {matching},dayCore.loading || !matching,
                            dayCore.error.takeIf {matching},::back) {
                            DayUsage(visibleUsage,{calendarDevice=it},days::refresh)
                        }
                    }
                    "prepare" -> if(selected != null) PrepareFocus(selected,state,::back) { command -> launch(command, selected.id) }
                    "work", "workEditor" -> {
                        val session = state.sessions.firstOrNull { it.id == sessionId }
                        if(session != null) {
                            if(screen == "workEditor") WorkEditor(session,state,model,message,::back) { saved.removeState(key); screen = "work" }
                            else WorkDetail(session,state,model,::back,{ screen = "workEditor" },{ promptId = null; recallBack = "work"; screen = "recallEdit" },::openWork)
                        } else if(!state.loading) Box(Modifier.padding(20.dp)) { PillButton("Record no longer available · Back to Today", { screen = "root" }, icon = Lucide.ArrowLeft) }
                    }
                    "recallEdit" -> {
                        val prompt = state.growth.prompts.firstOrNull { it.id == promptId }
                        val source = state.sessions.firstOrNull { it.id == (prompt?.sourceSessionId ?: sessionId) }
                        if(source != null && (promptId == null || prompt != null)) RecallEditor(source,prompt,state,model,message,::back) { id -> saved.removeState(key); promptId = id; tab = "recall"; screen = "recallPractice" }
                        else if(!state.loading) Box(Modifier.padding(20.dp)) { PillButton("Source no longer available · Back to Today", { screen = "root" }, icon = Lucide.ArrowLeft) }
                    }
                    "recallPractice" -> {
                        val prompt = state.growth.prompts.firstOrNull { it.id == promptId }
                        if(prompt != null) RecallPractice(prompt,state,model,message,{ saved.removeState(key); tab = "recall"; screen = "root" },{ recallBack = "recallPractice"; screen = "recallEdit" },::openWork)
                        else if(!state.loading) Box(Modifier.padding(20.dp)) { PillButton("Question no longer available · Back to Recall", { screen = "root" }, icon = Lucide.ArrowLeft) }
                    }
                    "leaderboard" -> Leaderboard(state, ::openTask, back = { screen = "root" })
                    "planner" -> PlannerScreen(state, model, ::back, ::prepare, ::openTask)
                    "settings" -> Settings(state,model,{ screen = "root" },::openTask,usage)
                    "editor" -> if(selectedId != null && state.loading) CircularProgressIndicator()
                        else if(selectedId != null && selected == null) LaunchedEffect(Unit) { screen = editorBack }
                        else TaskEditor(selected,state.categories,message,::back,model::addCategory,initialCategoryId = if (selected == null) newTaskCategoryId else null) { name,description,category,icon,accent,priority,dueDate -> model.saveTask(selected,name,description,category,icon,accent,priority,dueDate) { saved.removeState(key); screen = editorBack } }
                    "detail" -> if(selected != null) TaskDetail(selected,state,::back,{ editorBack = "detail"; screen = "editor" },
                        { model.setCompleted(selected.id,it) },{ model.saveNote(selected.id,it) },{ model.archive(selected.id,true) { screen = previousScreen } },
                        startFocus = { start(selected) }, notebook = { notebookBack = "detail"; screen = "notebook" }, focusControls = {
                            if(!selected.archived) TaskFocusSettings(selected,state.preferences.firstOrNull { it.taskId == selected.id } ?: TaskPreferencesRecord(selected.id),message,requestAlerts) { minutes,minute,enabled,onFinished -> model.savePreferences(selected.id,minutes,minute,enabled,{ onFinished(true) },{ onFinished(false) }) }
                        }, nextStepControls = {
                            NextStepCard(selected.id, currentNextStep(selected.id, state.nextSteps), selected.archived,
                                { text, expected, done -> model.setNextStep(selected.id, text, expected, done) }, model::finishNextStep)
                        }) else if(!state.loading) LaunchedEffect(Unit) { screen = previousScreen }
                    "notebook" -> if(selected != null) TaskNotebook(selected,state,::back,::openSession) else if(!state.loading) LaunchedEffect(Unit) { screen = "root" }
                    "focus" -> {
                        val session = focusSessionForRoute(sessionId,state.sessions)
                        val task = state.tasks.firstOrNull { it.id == session?.taskId }
                        if(session != null && task != null) FocusScreen(session,task,now,message,::back,{ cmd,onApplied -> model.session(cmd) { result ->
                            onApplied(result == CommandResult.Applied)
                            if(result == CommandResult.Ignored) model.reportError("This session has changed. Open it again to see the latest state.")
                        } },{ start(task,true) },{ start(task) }, nextStepControls = {
                            NextStepCard(task.id, currentNextStep(task.id, state.nextSteps), task.archived,
                                { text, expected, done -> model.setNextStep(task.id, text, expected, done) }, model::finishNextStep)
                        }, workContext = state.growth.work.firstOrNull { it.sessionId == session.id }, captureWork = {
                            workTrail = emptyList(); workBack = "root"; sessionId = session.id; screen = "workEditor"
                        })
                        else if(state.loading) CircularProgressIndicator()
                        else Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Text("No active session."); PillButton("Back to Today", { screen = "root" }, icon = Lucide.ArrowLeft) }
                    }
                    else -> Column(Modifier.fillMaxSize()) {
                        if(stripSession != null) state.tasks.firstOrNull { it.id == stripSession.taskId }?.let { task ->
                            FocusStrip(stripSession,task,now,{ openSession(stripSession.id) }) {
                                model.session(if(stripSession.status == SessionStatus.PAUSED) SessionCommand.Resume(stripSession.id,stripSession.generation) else SessionCommand.Pause(stripSession.id,stripSession.generation))
                            }
                        }
                        Box(Modifier.weight(1f)) {
                            when(tab) {
                                "analytics" -> AnalyticsScreen(state, model, usageState, { screen = "planner" }, ::openCalendar)
                                "progress" -> ProgressScreen(state,model,message,::prepare,::openWork,::openTask,{ screen = "leaderboard" },::openCalendar)
                                "recall" -> RecallScreen(state) { promptId = it; screen = "recallPractice" }
                                "reading" -> ReadingScreen(state, model)
                                else -> TodayScreen(state,::openTask,::prepare,::openWork,{ tab = "progress" },{ tab = "recall" },{ selectedId = null; newTaskCategoryId = null; editorBack = "root"; screen = "editor" },{ screen = "settings" },model::setCompleted, usageState, {usage.refresh()}, {screen = "settings"}, coreState.phase == CoreReadPhase.ERROR, model::retryCoreRead,::openCalendar,::openTodayDetails, { tab = "analytics" }, { screen = "planner" }, { tab = "reading" }, logReadingPage = { goal, page -> model.logReadingPage(goal, page) },
                                    onSyncGoogleTasks = syncGoogleTasksNow, syncingGoogleTasks = syncingGoogleTasks,
                                    googleTasksNeedsConsent = googleTasksNeedsConsent,
                                    addTaskIn = { column ->
                                        fun openEditor(categoryId: String) { selectedId = null; newTaskCategoryId = categoryId; editorBack = "root"; screen = "editor" }
                                        val existing = state.categories.firstOrNull { it.name.trim().equals(column, ignoreCase = true) }
                                        if (existing != null) openEditor(existing.id) else model.addCategory(column) { id -> openEditor(id) }
                                    })
                            }
                        }
                    }
                }
            }
        }
    }
    if(conflictId != null) AlertDialog(onDismissRequest = { conflictId = null }, title = { Text("A session is already active") },
        text = { Text("Return to it and pause or cancel before starting another session.") },
        confirmButton = { PillButton("Open active session", { val id = conflictId!!; conflictId = null; openSession(id) }, filled = true) },
        dismissButton = { PillButton("Stay here", { conflictId = null }) })
}
