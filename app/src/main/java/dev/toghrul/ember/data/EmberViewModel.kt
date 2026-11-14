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
    private fun readCore() = combine(dao.observeTasks(), dao.observeCategories(), dao.observeCompletions(), dao.observeSessions(), dao.observePreferences()) { tasks, categories, entries, sessions, preferences ->
        EmberState(tasks, categories, entries, loading = false, sessions = sessions, preferences = preferences)
    }.combine(dao.observeNextSteps()) { state, nextSteps -> state.copy(nextSteps = nextSteps) }
        .combine(growth) { state, growth -> state.copy(growth = growth) }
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

    fun saveTask(existing: TaskRecord?, name: String, description: String, categoryId: String?, icon: Int, accent: Int, onSaved: () -> Unit) = action(onSaved) {
        validateTaskFields(name, description, icon, accent)
        require(categoryId == null || dao.categories().any { it.id == categoryId }) { "Choose an existing category." }
        val task = (existing ?: TaskRecord(UUID.randomUUID().toString(), name.trim())).copy(
            name = name.trim(), description = description.trim(), categoryId = categoryId, icon = icon, accent = accent)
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
                val result = withContext(Dispatchers.IO) { store.dispatch(command) }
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
        refreshDate()
    }

}
