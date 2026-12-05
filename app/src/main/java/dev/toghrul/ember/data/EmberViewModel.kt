package dev.toghrul.ember.data

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.toghrul.ember.reminders.*
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID

data class GrowthState(
    val outcomes: List<OutcomeRecord> = emptyList(),
    val milestones: List<MilestoneRecord> = emptyList(),
    val work: List<WorkRecord> = emptyList(),
    val prompts: List<RecallPromptRecord> = emptyList(),
    val attempts: List<RecallAttemptRecord> = emptyList(),
)

data class EmberState(
    val tasks: List<TaskRecord> = emptyList(),
    val categories: List<CategoryRecord> = emptyList(),
    val completions: List<CompletionRecord> = emptyList(),
    val today: LocalDate = LocalDate.now(),
    val loading: Boolean = true,
    val sessions: List<SessionRecord> = emptyList(),
    val preferences: List<TaskPreferencesRecord> = emptyList(),
    val nextSteps: List<NextStepRecord> = emptyList(),
    val growth: GrowthState = GrowthState(),
    val availableTimeEntries: List<AvailableTimeEntryRecord> = emptyList(),
    val googleTaskLists: List<GoogleTaskListRecord> = emptyList(),
    val syncStates: List<SyncStateRecord> = emptyList(),
    val experimentConfigs: List<ExperimentConfigRecord> = emptyList(),
    val dailyCheckins: List<DailyCheckinRecord> = emptyList(),
    val readingGoals: List<ReadingGoalRecord> = emptyList(),
    val readingLogs: List<ReadingLogRecord> = emptyList(),
)

private data class V11State(
    val availableTimeEntries: List<AvailableTimeEntryRecord> = emptyList(),
    val googleTaskLists: List<GoogleTaskListRecord> = emptyList(),
    val syncState: SyncStateRecord? = null,
    val experimentConfigs: List<ExperimentConfigRecord> = emptyList(),
    val dailyCheckins: List<DailyCheckinRecord> = emptyList(),
)

class EmberViewModel(application: Application) : AndroidViewModel(application) {
    private val store = EmberStore.get(application)
    private val dao = store.dao
    private val day = MutableStateFlow(LocalDate.now())
    private val dateChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { refreshDate() }
    }
    private val notification = MutableStateFlow<String?>(null)
    val message = notification.asStateFlow()
    private val growth = combine(dao.observeOutcomes(), dao.observeMilestones(), dao.observeWorkRecords(), dao.observeRecallPrompts(), dao.observeRecallAttempts()) { o, m, w, p, a -> GrowthState(o, m, w, p, a) }
    private val v11 = combine(
        dao.observeAvailableTimeEntries(),
        dao.observeGoogleTaskLists(),
        dao.observeSyncState(GOOGLE_TASKS_PROVIDER),
        dao.observeExperimentConfig(),
        dao.observeDailyCheckins(),
    ) { avail, lists, sync, exp, checkins -> V11State(avail, lists, sync, exp, checkins) }
    private fun readCore() = combine(dao.observeTasks(), dao.observeCategories(), dao.observeCompletions(), dao.observeSessions(), dao.observePreferences()) { tasks, categories, entries, sessions, preferences ->
        EmberState(tasks, categories, entries, loading = false, sessions = sessions, preferences = preferences)
    }.combine(dao.observeNextSteps()) { state, nextSteps -> state.copy(nextSteps = nextSteps) }
        .combine(growth) { state, growth -> state.copy(growth = growth) }
        .combine(v11) { state, extra ->
            state.copy(
                availableTimeEntries = extra.availableTimeEntries,
                googleTaskLists = extra.googleTaskLists,
                syncStates = listOfNotNull(extra.syncState),
                experimentConfigs = extra.experimentConfigs,
                dailyCheckins = extra.dailyCheckins,
            )
        }
        .combine(dao.observeReadingGoals().combine(dao.observeReadingLogs()) { g, l -> g to l }) { state, (goals, logs) ->
            state.copy(readingGoals = goals, readingLogs = logs)
        }
        .combine(day) { state, today -> state.copy(today = today) }

    private val coreRetry = MutableStateFlow(0)
    val coreReadState = coreReadStates(coreRetry, ::readCore) {
        it.tasks.isEmpty() && it.sessions.isEmpty() && it.categories.isEmpty() && it.growth.work.isEmpty() && it.growth.prompts.isEmpty()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CorePanelState())
    val state = coreReadState.map { it.payload ?: EmberState() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EmberState())
    fun retryCoreRead() { coreRetry.value++ }

    init {
        val dateFilter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= 33) application.registerReceiver(dateChanges, dateFilter, Context.RECEIVER_NOT_EXPORTED)
        else application.registerReceiver(dateChanges, dateFilter)
        viewModelScope.launch {
            while (isActive) {
                refreshDate()
                val now = ZonedDateTime.now()
                val next = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
                delay(Duration.between(now, next).toMillis().coerceAtLeast(1000))
            }
        }
    }
    override fun onCleared() {
        getApplication<Application>().unregisterReceiver(dateChanges)
        super.onCleared()
    }
    fun refreshDate() { day.value = LocalDate.now() }
    fun clearMessage() { notification.value = null }
    fun reportError(text: String) { notification.value = text }

    private fun action(success: (() -> Unit)? = null, failure: (() -> Unit)? = null, block: suspend () -> Unit) {
        notification.value = null
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { block() }
                success?.invoke()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                notification.value = if (e is IllegalArgumentException) e.message ?: "Please check your input."
                else "Couldn't save your changes. Please try again."
                failure?.invoke()
            }
        }
    }

    fun saveTask(
        existing: TaskRecord?,
        name: String,
        description: String,
        categoryId: String?,
        icon: Int,
        accent: Int,
        priority: Int = existing?.priority ?: TaskPriority.MEDIUM.value,
        dueDate: String? = existing?.dueDate,
        onSaved: () -> Unit,
    ) = action(onSaved) {
        validateTaskFields(name, description, icon, accent)
        require(priority in TaskPriority.LOW.value..TaskPriority.URGENT.value) { "Choose a valid task priority." }
        val cleanDue = validateDueDate(dueDate)
        require(categoryId == null || dao.categories().any { it.id == categoryId }) { "Choose an existing category." }
        val task = (existing ?: TaskRecord(UUID.randomUUID().toString(), name.trim())).copy(
            name = name.trim(),
            description = description.trim(),
            categoryId = categoryId,
            icon = icon,
            accent = accent,
            priority = priority,
            dueDate = cleanDue,
        )
        store.mutate { dao.saveTask(task) }
    }

    fun addCategory(name: String, onSaved: (String) -> Unit) {
        val id = UUID.randomUUID().toString()
        action({ onSaved(id) }) {
            val clean = name.trim()
            require(clean.length in 1..40) { "Enter a category name with 1–40 characters." }
            require(dao.categories().none { it.name.equals(clean, ignoreCase = true) }) { "That category already exists." }
            store.mutate { dao.saveCategory(CategoryRecord(id, clean)) }
        }
    }

    fun setCompleted(taskId: String, completed: Boolean) = action {
        store.setCompleted(taskId, completed)
        refreshDate()
        queueGoogleCompletion(taskId, completed)
    }

    fun saveNote(taskId: String, note: String) = action {
        require(note.length <= 2000) { "Keep the note within 2,000 characters." }
        val date = LocalDate.now().toString()
        require(dao.completions().any { it.taskId == taskId && it.date == date }) { "Complete this task today before saving a note." }
        store.mutate { dao.saveNote(taskId, date, note.trim()) }
        notification.value = "Note saved."
    }

    fun archive(taskId: String, archived: Boolean, onSaved: () -> Unit = {}) = action(onSaved) { store.archive(taskId, archived) }
    fun setNextStep(taskId: String, text: String, expected: NextStepRecord?, onFinished: (Boolean) -> Unit) =
        action({ onFinished(true) }, { onFinished(false) }) { store.setNextStep(taskId, text, expected) }
    fun finishNextStep(expected: NextStepRecord, onFinished: (Boolean) -> Unit) =
        action({ onFinished(true) }, { onFinished(false) }) { store.finishNextStep(expected) }

    fun resume() = action { refreshDate(); EmberRuntime.reconcile(getApplication(), store, ReconcileReason.LAUNCH) }
    fun savePreferences(taskId: String, minutes: Int, minute: Int?, enabled: Boolean, onSaved: () -> Unit, onFailed: () -> Unit = {}) = action(onSaved,onFailed) {
        store.savePreferences(taskId, minutes, minute, enabled)
    }
    fun session(command: SessionCommand, onResult: (CommandResult) -> Unit = {}) {
        notification.value = null
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    store.dispatch(command).also { r ->
                        // "Complete task today" after a focus session also completes a Google task in Google Tasks.
                        if (command is SessionCommand.Review && command.completeToday && r == CommandResult.Applied) {
                            dao.sessions().firstOrNull { it.id == command.id }?.let { queueGoogleCompletion(it.taskId, true) }
                        }
                    }
                }
                onResult(result)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                val error = (e as? IllegalArgumentException)?.message ?: "Couldn't save this session. Please try again."
                notification.value = error
                onResult(CommandResult.Failed(error))
            }
        }
    }

    fun growthAction(onFinished: (Boolean) -> Unit, block: suspend EmberStore.() -> Unit) =
        action({ onFinished(true) }, { onFinished(false) }) { store.block() }

    fun exportBackup(onReady: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    BackupCodec.encode(store.snapshot()).also {
                        require(it.toByteArray(Charsets.UTF_8).size <= BackupCodec.MAX_BYTES) { "Your data exceeds the current 8 MB backup limit." }
                    }
                }
                onReady(text)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { notification.value = "Couldn't prepare your backup. Please try again." }
        }
    }
    fun importBackup(text: String) = action({ notification.value = "Backup restored." }) {
        store.restore(BackupCodec.decode(text))
        googleOutbox.clear() // queued Google changes belonged to the replaced data
        refreshDate()
    }

    fun saveAvailableTime(minutes: Int, date: LocalDate = LocalDate.now(), note: String? = null, onSaved: () -> Unit = {}) = action(onSaved) {
        validateAvailableMinutes(minutes)
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        require(cleanNote == null || cleanNote.length <= 1000) { "Keep note within 1,000 characters." }
        val nowMs = store.clock().wallMs
        store.mutate {
            dao.saveAvailableTimeEntry(
                AvailableTimeEntryRecord(
                    id = UUID.randomUUID().toString(),
                    date = date.toString(),
                    availableMinutes = minutes,
                    note = cleanNote,
                    createdAtMs = nowMs,
                ),
            )
        }
        notification.value = "Available time saved."
    }

    fun deleteAvailableTime(id: String) = action {
        store.mutate { dao.deleteAvailableTimeEntry(id) }
    }

    fun startExperiment(startDate: LocalDate = LocalDate.now(), hardwareMode: ExperimentHardwareMode = ExperimentHardwareMode.STANDARD) = action {
        val nowMs = store.clock().wallMs
        store.mutate {
            dao.saveExperimentConfig(
                ExperimentConfigRecord(
                    id = "default",
                    startDate = startDate.toString(),
                    primaryDays = 30,
                    plannedEndDate = startDate.plusDays(29).toString(),
                    extensionCount = 0,
                    extensionReason = null,
                    status = ExperimentStatus.ACTIVE,
                    stopReason = null,
                    hardwareMode = hardwareMode,
                    createdAtMs = nowMs,
                    updatedAtMs = nowMs,
                ),
            )
        }
        notification.value = "30-day observational window started."
    }

    fun extendExperiment(config: ExperimentConfigRecord, reason: String) = action {
        require(config.extensionCount < 3) { "Maximum of three 14-day extensions reached." }
        val clean = reason.trim().ifEmpty { "Sample size adequacy thresholds not yet met." }
        val nextCount = config.extensionCount + 1
        val start = LocalDate.parse(config.startDate)
        val newEnd = start.plusDays((config.primaryDays + nextCount * 14 - 1).toLong())
        store.mutate {
            dao.saveExperimentConfig(
                config.copy(
                    extensionCount = nextCount,
                    plannedEndDate = newEnd.toString(),
                    extensionReason = clean.take(1000),
                    updatedAtMs = store.clock().wallMs,
                ),
            )
        }
        notification.value = "Extended observational window by 14 days."
    }

    fun stopExperiment(config: ExperimentConfigRecord, reason: String) = action {
        val clean = reason.trim().ifEmpty { "Stopped by user." }
        store.mutate {
            dao.saveExperimentConfig(
                config.copy(
                    status = ExperimentStatus.STOPPED_EARLY,
                    stopReason = clean.take(1000),
                    updatedAtMs = store.clock().wallMs,
                ),
            )
        }
        notification.value = "Observational window closed."
    }

    fun addReadingGoal(title: String, author: String?, totalPages: Int, startPage: Int, targetDate: LocalDate, onSaved: () -> Unit = {}) = action(onSaved) {
        val today = LocalDate.now()
        validateReadingGoal(title, totalPages, startPage, today, targetDate)
        store.mutate {
            dao.saveReadingGoal(ReadingGoalRecord(UUID.randomUUID().toString(), title.trim(), author?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_BOOK_TITLE),
                totalPages, startPage, today.toString(), targetDate.toString(), store.clock().wallMs))
        }
    }

    fun updateReadingGoal(goal: ReadingGoalRecord, totalPages: Int, targetDate: LocalDate, onSaved: () -> Unit = {}) = action(onSaved) {
        validateReadingGoal(goal.title, totalPages, goal.startPage, LocalDate.parse(goal.startDate), targetDate)
        store.mutate {
            val maxLogged = dao.readingLogs().filter { it.goalId == goal.id }.maxOfOrNull { it.page } ?: 0
            require(maxLogged <= totalPages) { "You already logged page $maxLogged, so the book has at least that many pages." }
            dao.saveReadingGoal(goal.copy(totalPages = totalPages, targetDate = targetDate.toString()))
        }
    }

    /** Records the page reached on [date]. Null removes that day's entry, leaving it unrecorded rather than zero. */
    fun logReadingPage(goal: ReadingGoalRecord, page: Int?, date: LocalDate = LocalDate.now(), onSaved: () -> Unit = {}) = action(onSaved) {
        val key = date.toString()
        store.mutate {
            val goal = dao.readingGoal(goal.id) ?: throw IllegalArgumentException("This book no longer exists.")
            if (page == null) dao.deleteReadingLog(goal.id, key)
            else {
                validateReadingPage(page, goal)
                val existing = dao.readingLog(goal.id, key)
                dao.saveReadingLog(ReadingLogRecord(existing?.id ?: UUID.randomUUID().toString(), goal.id, key, page, store.clock().wallMs))
                val finished = page >= goal.totalPages
                if (finished != (goal.finishedAtMs != null)) dao.saveReadingGoal(goal.copy(finishedAtMs = if (finished) store.clock().wallMs else null))
            }
        }
    }

    fun archiveReadingGoal(goal: ReadingGoalRecord, archived: Boolean) = action {
        store.mutate { dao.saveReadingGoal(goal.copy(archived = archived)) }
    }

    fun deleteReadingGoal(goal: ReadingGoalRecord) = action {
        store.mutate { dao.deleteReadingGoal(goal.id) }
    }

    fun setDailyCheckin(date: LocalDate, status: DailyCheckinStatus?, note: String? = null) = action {
        val key = date.toString()
        val nowMs = store.clock().wallMs
        store.mutate {
            if (status == null) {
                dao.deleteDailyCheckin(key)
            } else {
                val existing = dao.dailyCheckin(key)
                dao.saveDailyCheckin(
                    DailyCheckinRecord(
                        date = key,
                        status = status,
                        note = note?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                        recordedAtMs = existing?.recordedAtMs ?: nowMs,
                        updatedAtMs = nowMs,
                    ),
                )
            }
        }
    }

    private val googleSync = SingleFlight()
    private val googleSyncAgain = java.util.concurrent.atomic.AtomicBoolean(false)
    private val googleOutbox: GoogleTasksOutbox = SharedPrefsGoogleTasksOutbox.get(application)
    /** True while a Google Tasks sync is running, so refresh buttons can disable themselves. */
    val syncingGoogleTasks: StateFlow<Boolean> = googleSync.active
    private val _googleTasksNeedsConsent = MutableStateFlow(false)
    /** Google wants the user to approve access once (e.g. after Ember asked to mark tasks done). Tap sync to fix. */
    val googleTasksNeedsConsent: StateFlow<Boolean> = _googleTasksNeedsConsent.asStateFlow()

    /**
     * Two-way Google Tasks sync: sends queued completion changes, then pulls Manage, University and Projects.
     * A call while one is running is not dropped: one more run follows with the same token, so a change made
     * mid-sync still goes out. [silent] syncs never post a Snackbar; Room's flows refresh Today on their own.
     * The token is used for this call only and never stored.
     */
    fun syncGoogleTasks(accessToken: String? = null, silent: Boolean = false): Boolean {
        if (!googleSync.tryEnter()) { googleSyncAgain.set(true); return false }
        if (!silent) notification.value = null
        viewModelScope.launch {
            try {
                var res: GoogleTasksSyncResult
                do {
                    googleSyncAgain.set(false)
                    res = withContext(Dispatchers.IO) { GoogleTasksSyncRepository(store, outbox = googleOutbox).sync(accessToken) }
                } while (googleSyncAgain.get() && res is GoogleTasksSyncResult.Synced)
                if (res is GoogleTasksSyncResult.Synced && accessToken != null) {
                    _googleTasksNeedsConsent.value = false
                    GoogleTasksSyncWorker.schedule(getApplication())
                }
                if (!silent) notification.value = when (res) {
                    is GoogleTasksSyncResult.Synced -> googleSyncMessage(res)
                    is GoogleTasksSyncResult.MissingCredentials -> res.reason
                    is GoogleTasksSyncResult.Failed -> res.message
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (!silent) notification.value = "Couldn't sync Google Tasks. Please try again." }
            finally { googleSync.exit() }
        }
        return true
    }

    /**
     * Background-safe sync without any UI: asks Google for a token silently. When access must be approved first it
     * only raises [googleTasksNeedsConsent]; offline or Play services errors are ignored (the next attempt retries).
     */
    fun autoSyncGoogleTasks() {
        viewModelScope.launch {
            when (val token = withContext(Dispatchers.IO) { GoogleTasksAuthorizer.silentToken(getApplication()) }) {
                is SilentToken.Granted -> syncGoogleTasks(token.accessToken, silent = true)
                SilentToken.NeedsConsent -> _googleTasksNeedsConsent.value = true
                is SilentToken.Unavailable -> Unit
            }
        }
    }

    /** Queues a Google task's new completion state and pushes it right away when possible. Local tasks: no-op. */
    private suspend fun queueGoogleCompletion(taskId: String, completed: Boolean) {
        val task = dao.tasks().firstOrNull { it.id == taskId } ?: return
        if (task.sourceProvider != TaskSourceProvider.GOOGLE_TASKS) return
        val externalId = task.externalTaskId ?: return
        val listId = task.externalListId ?: return
        googleOutbox.put(PendingCompletion(externalId, listId, completed))
        withContext(Dispatchers.Main) { autoSyncGoogleTasks() }
    }

    suspend fun loadUsageSnapshot(): Triple<UsageSourceRecord?, List<UsageWindowRecord>, List<UsageIntervalRecord>> =
        withContext(Dispatchers.IO) {
            val usageDao = store.db.usageDao()
            Triple(usageDao.localSource(), usageDao.allWindows(), usageDao.allIntervals())
        }

    fun exportFullArchive(format: String, anonymizePackages: Boolean, onReady: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    val manager = DataLifecycleManager(store)
                    java.io.StringWriter().also { sw ->
                        if (format == "csv") manager.exportFullArchiveCsv(sw, anonymizePackages)
                        else manager.exportFullArchiveJson(sw, anonymizePackages)
                    }.toString()
                }
                onReady(text)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                notification.value = (e as? IllegalArgumentException)?.message ?: "Couldn't prepare full archive export."
            }
        }
    }

    fun deleteAllUserData(confirmationToken: String, onDone: (DeleteVerificationResult) -> Unit) {
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    DataLifecycleManager(store).deleteAllUserData(confirmationToken)
                }
                if (result.completelyCleared) googleOutbox.clear()
                refreshDate()
                notification.value = if (result.completelyCleared) "All local Ember data deleted." else "Deletion incomplete."
                onDone(result)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                notification.value = (e as? IllegalArgumentException)?.message ?: "Couldn't delete data."
            }
        }
    }

}
