package dev.toghrul.ember.data

import android.app.Application
import android.content.*
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** Usage initialization and failures never gate the core model or focus commands. */
class UsageViewModel internal constructor(application: Application, private val buildRepository: suspend () -> UsageRepository) : AndroidViewModel(application) {
    constructor(application: Application) : this(application, {
        val clock={androidClock(application)}
        val legacy=AndroidUsagePreferences(application).read()
        val store=UsageStore(EmberStore.get(application).db,legacy.deviceId,clock)
        store.ensureLocal(legacy)
        UsageRepository.create(AndroidUsageReader(AndroidUsagePlatform(application)),store,clock)
    })
    private val app = application
    private var repository: UsageRepository? = null
    private var observation: Job? = null
    private var refreshJob: Job? = null
    private var resumed = false
    private fun request(device: String): UsageRequest {
        val zone = ZoneId.systemDefault()
        return UsageRequest(UUID.randomUUID().toString(), device, LocalDate.now(zone), zone.id, System.currentTimeMillis())
    }
    private val mutable = MutableStateFlow(UsagePanelState(request("pending"), phase = UsagePhase.LOADING))
    val state = mutable.asStateFlow()
    private val collecting = MutableStateFlow(false)
    val enabled = collecting.asStateFlow()
    private val initialization = Mutex()
    private suspend fun ready(): UsageRepository? = initialization.withLock {
        repository?.let { return@withLock it }
        val repo = try { withContext(Dispatchers.IO) { buildRepository() } }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { null }
        if (repo == null) {
            mutable.value = UsagePanelState(request("unavailable"), phase = UsagePhase.ERROR,
                problem = UsageProblem(UsageProblemCode.STORE_FAILED, true))
        } else {
            repository = repo
            collecting.value = repo.collectionEnabled
            observation = viewModelScope.launch { repo.state.collect { mutable.value = it } }
        }
        repo
    }
    private val dates = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { if (resumed) refresh(false) }
    }
    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED); addAction(Intent.ACTION_TIME_CHANGED); addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(dates, filter, Context.RECEIVER_NOT_EXPORTED)
        else app.registerReceiver(dates, filter)
    }
    fun onResume() { resumed = true; refresh(false) }
    fun onPause() { resumed = false }
    fun refresh(force: Boolean = true) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val repo = ready() ?: return@launch
            if (force) repo.refresh(request(repo.deviceId)) else repo.select(request(repo.deviceId))
        }
    }
    fun setEnabled(value: Boolean, onEnabled: () -> Unit = {}) {
        viewModelScope.launch {
            val repo = ready() ?: return@launch
            if (repo.setCollectionEnabled(value)) {
                collecting.value = value
                if (value) onEnabled()
                refresh()
            }
        }
    }
    fun clear() {
        viewModelScope.launch { ready()?.let { repo -> if (repo.clearUsage()) collecting.value = false } }
    }
    fun settingsUnavailable() { repository?.reportSettingsUnavailable() }
    suspend fun exportUsage(days: Int): ByteArray = (ready() ?: error("Phone activity is unavailable")).exportUsage(days)
    override fun onCleared() {
        observation?.cancel()
        app.unregisterReceiver(dates)
        super.onCleared()
    }
}
