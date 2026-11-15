package dev.toghrul.ember.data

import android.content.Context
import androidx.work.*
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

/** Shared single-flight collector for foreground refresh and WorkManager. */
class PhoneUsageRuntime internal constructor(val store:UsageStore,val reader:UsageReader,val clock:()->ClockReading) {
    val collector=UsageCollector(reader,store,clock)
    private val scheduling=Mutex()
    suspend fun repository()=UsageRepository.create(reader,store,clock,collector)
    suspend fun reconcile(context:Context)=withContext(Dispatchers.IO) {
        scheduling.withLock { UsageWork.reconcile(context,store.source(),reader.access()) }
    }
    companion object {
        private val initialization=Mutex()
        private var instance:PhoneUsageRuntime?=null
        suspend fun get(context:Context):PhoneUsageRuntime=initialization.withLock {
            instance ?: withContext(Dispatchers.IO) {
                val app=context.applicationContext
                val clock={androidClock(app)}
                val legacy=AndroidUsagePreferences(app).read()
                val store=UsageStore(EmberStore.get(app).db,legacy.deviceId,clock)
                store.ensureLocal(legacy)
                PhoneUsageRuntime(store,AndroidUsageReader(AndroidUsagePlatform(app)),clock)
            }.also { instance=it }
        }
    }
}

object UsageWork {
    const val NAME="ember.phone-usage.v1"
    private const val DEVICE="device"
    private const val EPOCH="epoch"
    private const val GENERATION="generation"
    fun input(source:UsageSourceRecord):Data=workDataOf(DEVICE to source.deviceId,EPOCH to source.collectionEpochId,GENERATION to source.generation)
    fun matches(input:Data,source:UsageSourceRecord)=source.enabled && source.localSlot==1 &&
        input.getString(DEVICE)==source.deviceId && input.getString(EPOCH)==source.collectionEpochId &&
        input.getLong(GENERATION,-1)==source.generation

    suspend fun reconcile(context:Context,source:UsageSourceRecord,access:UsageAccess) {
        val manager=WorkManager.getInstance(context)
        val allowed=access==UsageAccess.GRANTED || access==UsageAccess.USER_STORAGE_LOCKED
        val operation=if(!source.enabled || source.localSlot!=1 || !allowed) manager.cancelUniqueWork(NAME)
        else manager.enqueueUniquePeriodicWork(NAME,ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<UsageWorker>(15,TimeUnit.MINUTES)
                .setInitialDelay(15,TimeUnit.MINUTES)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,15,TimeUnit.MINUTES)
                .setInputData(input(source)).build())
        checkNotNull(withTimeoutOrNull(5_000) { operation.await() }) { "Usage scheduling timed out" }
    }
}

class UsageWorker internal constructor(context:Context,parameters:WorkerParameters,
    private val open:suspend ()->PhoneUsageRuntime,private val reconcile:suspend ()->Unit):CoroutineWorker(context,parameters) {
    constructor(context:Context,parameters:WorkerParameters):this(context,parameters,
        {PhoneUsageRuntime.get(context)},{PhoneUsageRuntime.get(context).reconcile(context)})

    override suspend fun doWork():Result=withContext(Dispatchers.IO) {
        try {
            val runtime=open()
            if(!UsageWork.matches(inputData,runtime.store.source())) {reconcile();return@withContext Result.success()}
            val outcome=runtime.collector.collect()
            reconcile()
            when(outcome.problem?.code) {
                null,UsageProblemCode.COLLECTION_OFF,UsageProblemCode.ACCESS_REQUIRED,UsageProblemCode.UNSUPPORTED,
                UsageProblemCode.BEFORE_ENABLED -> Result.success()
                else -> Result.retry()
            }
        } catch(e:CancellationException) {throw e}
        catch(_:Exception) {Result.retry()}
    }
}
