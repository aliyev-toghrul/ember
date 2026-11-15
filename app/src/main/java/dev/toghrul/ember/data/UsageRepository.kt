package dev.toghrul.ember.data

import dev.toghrul.ember.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

data class UsageSettings(val deviceId:String,val enabled:Boolean=false,val consentStartMs:Long=0,val collectionEpochId:String="none",val generation:Long=0,val readFloorMs:Long=0,val awaitingAccess:Boolean=false,val hasObservedAccess:Boolean=false)
/** Legacy preference initializer; Room owns collection controls once the source exists. */
interface UsagePreferences { fun read():UsageSettings; fun write(value:UsageSettings) }

/** A selected day projected from the durable archive. Collection is independent of selection. */
class UsageRepository private constructor(private val reader:UsageReader,private val store:UsageStore,
    private val clock:()->ClockReading,initial:UsageSourceRecord,private val collector:UsageCollector) {
    private var source=initial
    private val control=Mutex()
    private var version=0L
    private val initialTime=clock().wallMs
    private val initialZone=ZoneId.systemDefault()
    private val mutable=MutableStateFlow(UsagePanelState(UsageRequest("initial",initial.deviceId,
        Instant.ofEpochMilli(initialTime).atZone(initialZone).toLocalDate(),initialZone.id,initialTime)))
    val state=mutable.asStateFlow()
    val deviceId get()=source.deviceId
    val collectionEnabled get()=source.enabled

    companion object {
        suspend fun create(reader:UsageReader,store:UsageStore,clock:()->ClockReading,
            collector:UsageCollector=UsageCollector(reader,store,clock)):UsageRepository =
            UsageRepository(reader,store,clock,store.maintainRetention(),collector)
    }
    fun sourceChanges()=store.changes()
    suspend fun reloadArchive()=control.withLock {
        try {
            source=withContext(Dispatchers.IO){store.source()}
            if(mutable.value.request.deviceId!=source.deviceId) {
                mutable.value=UsagePanelState(mutable.value.request,UsageAccess.UNSUPPORTED,problem=UsageProblem(UsageProblemCode.UNSUPPORTED))
                return@withLock
            }
            val access=if(!source.enabled) UsageAccess.OFF else withContext(Dispatchers.IO){reader.access()}
            val running=mutable.value.refresh==UsageRefresh.RUNNING
            val problem=if(access!=UsageAccess.GRANTED) accessProblem(access)
                else source.lastProblem?.let { UsageProblem(UsageProblemCode.valueOf(it),true) }
            publish(mutable.value.request,access,problem)
            if(running) mutable.value=mutable.value.copy(refresh=UsageRefresh.RUNNING)
        } catch(e:CancellationException){throw e}
        catch(_:Exception){storeFailed()}
    }
    fun reportArchiveUnavailable()=storeFailed()
    suspend fun setCollectionEnabled(enabled:Boolean):Boolean = control.withLock {
        version++
        try {
            source=withContext(Dispatchers.IO){store.setCollectionEnabled(enabled,clock().wallMs)}
            if(!enabled) publish(mutable.value.request,UsageAccess.OFF,UsageProblem(UsageProblemCode.COLLECTION_OFF))
            true
        } catch(e:CancellationException){throw e}
        catch(_:Exception){storeFailed();false}
    }
    suspend fun clearUsage():Boolean = control.withLock {
        version++
        try {
            source=withContext(Dispatchers.IO){store.clearUsage(clock().wallMs)}
            publish(mutable.value.request,UsageAccess.OFF,UsageProblem(UsageProblemCode.COLLECTION_OFF));true
        } catch(e:CancellationException){throw e}
        catch(_:Exception){storeFailed();false}
    }
    suspend fun select(request:UsageRequest)=read(request,false)
    suspend fun refresh(request:UsageRequest)=read(request,true)
    suspend fun exportUsage(days:Int):ByteArray = withContext(Dispatchers.IO) {
        require(days in setOf(1,7,30)) { "Choose 1, 7 or 30 days of usage." }
        val end=clock().wallMs
        val selected=UsageRange(maxOf(0,end-days*24*USAGE_HOUR_MS),end)
        UsageExportCodec.encode(store.exportSnapshot(selected))
    }
    fun reportSettingsUnavailable() {
        mutable.value=mutable.value.copy(refresh=UsageRefresh.FAILED,problem=UsageProblem(UsageProblemCode.SETTINGS_UNAVAILABLE,true))
    }
    private suspend fun read(request:UsageRequest,force:Boolean) {
        var ticket:Long?=null
        try {
            val shouldCollect=control.withLock {
                version++;ticket=version
                if(request.deviceId!=deviceId) {
                    mutable.value=UsagePanelState(request,UsageAccess.UNSUPPORTED,problem=UsageProblem(UsageProblemCode.UNSUPPORTED));return@withLock false
                }
                val prior=mutable.value
                mutable.value=if(prior.request.deviceId==request.deviceId && prior.request.day==request.day && prior.request.zoneId==request.zoneId)
                    prior.copy(request=request) else UsagePanelState(request,phase=UsagePhase.LOADING,refresh=UsageRefresh.RUNNING,problem=null)
                source=withContext(Dispatchers.IO){store.maintainRetention()}
                if(!source.enabled) {publish(request,UsageAccess.OFF,UsageProblem(UsageProblemCode.COLLECTION_OFF));return@withLock false}
                val access=withContext(Dispatchers.IO){reader.access()}
                source=withContext(Dispatchers.IO){store.reconcileAccess(access,clock().wallMs)}
                if(access!=UsageAccess.GRANTED) {publish(request,access,accessProblem(access));return@withLock false}
                if(request.elapsedRange()==null) {
                    mutable.value=UsagePanelState(request,access,problem=UsageProblem(UsageProblemCode.NO_ELAPSED_RANGE));return@withLock false
                }
                val cached=payload(request)
                val recent=source.lastProblem==null && source.lastSuccessfulReadAtMs?.let { clock().wallMs-it in 0..59_999 }==true
                if(!force && cached!=null && recent) {publish(request,access,null);return@withLock false}
                mutable.value=UsagePanelState(request,access,if(cached==null) UsagePhase.LOADING else phase(cached),UsageRefresh.RUNNING,cached,null)
                true
            }
            if(!shouldCollect) return
            val result=withContext(Dispatchers.IO){collector.collect(clock().wallMs)}
            control.withLock {
                if(ticket!=version) return@withLock
                source=withContext(Dispatchers.IO){store.source()}
                if(!source.enabled) publish(request,UsageAccess.OFF,UsageProblem(UsageProblemCode.COLLECTION_OFF))
                else publish(request,result.access,result.problem)
            }
        } catch(e:CancellationException) {
            control.withLock {if(ticket==version) mutable.value=mutable.value.copy(refresh=UsageRefresh.IDLE)}
            throw e
        } catch(_:Exception) {control.withLock {if(ticket==version) storeFailed()}}
    }
    private fun accessProblem(access:UsageAccess)=UsageProblem(when(access) {
        UsageAccess.NEEDS_ACCESS -> UsageProblemCode.ACCESS_REQUIRED
        UsageAccess.USER_STORAGE_LOCKED -> UsageProblemCode.STORAGE_LOCKED
        UsageAccess.OFF -> UsageProblemCode.COLLECTION_OFF
        else -> UsageProblemCode.UNSUPPORTED
    },access!=UsageAccess.OFF)
    private fun phase(data:UsageDayData)=if(data.coverage.unreadRanges.isNotEmpty() || data.coverage.uncertainRanges.isNotEmpty()) UsagePhase.PARTIAL
        else if(data.apps.isEmpty()) UsagePhase.EMPTY else UsagePhase.READY
    private suspend fun publish(request:UsageRequest,access:UsageAccess,problem:UsageProblem?) {
        val reason=when(problem?.code) {
            UsageProblemCode.COLLECTION_OFF -> CoverageReason.COLLECTION_STOPPED
            UsageProblemCode.ACCESS_REQUIRED,UsageProblemCode.UNSUPPORTED -> CoverageReason.ACCESS_UNVERIFIED
            UsageProblemCode.STORAGE_LOCKED -> CoverageReason.STORAGE_LOCKED
            UsageProblemCode.SOURCE_REQUERY_INCOMPLETE -> CoverageReason.SOURCE_REQUERY_INCOMPLETE
            UsageProblemCode.QUERY_FAILED,UsageProblemCode.SOURCE_UNAVAILABLE,UsageProblemCode.STORE_FAILED -> CoverageReason.QUERY_FAILED
            else -> null
        }
        val data=payload(request,reason)
        val failed=problem?.code in setOf(UsageProblemCode.QUERY_FAILED,UsageProblemCode.SOURCE_UNAVAILABLE,UsageProblemCode.SOURCE_REQUERY_INCOMPLETE,UsageProblemCode.STORE_FAILED)
        mutable.value=UsagePanelState(request,access,when {
            data!=null -> phase(data)
            failed -> UsagePhase.ERROR
            else -> UsagePhase.UNAVAILABLE
        },if(failed) UsageRefresh.FAILED else UsageRefresh.IDLE,data,problem)
    }
    private suspend fun payload(request:UsageRequest,extra:CoverageReason?=null):UsageDayData? = withContext(Dispatchers.IO) {
        val data=store.readDay(request) ?: return@withContext null
        val rows=data.apps.map { row -> row.copy(appId="android-package:${row.packageName}",label=reader.label(row.packageName)) }
        if(extra==null) data.copy(apps=rows) else data.copy(apps=rows,coverage=data.coverage.copy(
            uncertainRanges=(data.coverage.uncertainRanges+CoverageUncertainty(data.range,extra)).distinct(),reasons=data.coverage.reasons+extra))
    }
    private fun storeFailed() {
        val old=mutable.value
        mutable.value=old.copy(phase=if(old.payload==null) UsagePhase.ERROR else UsagePhase.PARTIAL,
            refresh=UsageRefresh.FAILED,problem=UsageProblem(UsageProblemCode.STORE_FAILED,true))
    }
}
