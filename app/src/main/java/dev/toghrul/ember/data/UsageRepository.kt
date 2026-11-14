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
import java.util.UUID
import kotlin.math.abs

data class UsageSettings(val deviceId:String,val enabled:Boolean=false,val consentStartMs:Long=0,val collectionEpochId:String="none",val generation:Long=0,val readFloorMs:Long=0,val awaitingAccess:Boolean=false,val hasObservedAccess:Boolean=false)
interface UsagePreferences { fun read():UsageSettings; fun write(value:UsageSettings) }

/** A single phone's temporary snapshots. Only consent/source preferences survive Android closing Ember. */
class UsageRepository(private val reader:UsageReader,private val preferences:UsagePreferences,private val clock:()->ClockReading) {
    private var settings=preferences.read()
    private val processFloor=clock().wallMs
    private val control=Mutex()
    private val reading=Mutex()
    private var version=0L
    private var lastClock:ClockReading?=null
    private val captures=linkedMapOf<String,Capture>()
    private data class Capture(val range:UsageRange,val replay:ReplayResult,val labels:Map<String,String?>,val atMs:Long)
    private data class Ticket(val version:Long,val request:UsageRequest,val settings:UsageSettings,val range:UsageRange,val clock:ClockReading)
    private val initialZone=ZoneId.systemDefault()
    private val mutable=MutableStateFlow(UsagePanelState(UsageRequest("initial",settings.deviceId,Instant.ofEpochMilli(processFloor).atZone(initialZone).toLocalDate(),initialZone.id,processFloor)))
    val state=mutable.asStateFlow()
    val deviceId get()=settings.deviceId
    val collectionEnabled get()=settings.enabled

    private fun sameDay(a:UsageRequest,b:UsageRequest)=a.deviceId==b.deviceId && a.day==b.day && a.zoneId==b.zoneId
    private suspend fun save(value:UsageSettings):Boolean {
        return try { withContext(Dispatchers.IO){preferences.write(value)};settings=value;true }
        catch(e:CancellationException){throw e}
        catch(_:Exception){mutable.value=mutable.value.copy(refresh=UsageRefresh.FAILED,problem=UsageProblem(UsageProblemCode.STORE_FAILED,true));false}
    }
    suspend fun setCollectionEnabled(enabled:Boolean):Boolean = control.withLock {
        val now=clock().wallMs
        version++
        val allowed=withContext(Dispatchers.IO){reader.access()==UsageAccess.GRANTED}
        val value=settings.copy(enabled=enabled,consentStartMs=if(enabled) maxOf(now,settings.readFloorMs) else settings.consentStartMs,
            collectionEpochId=if(enabled) UUID.randomUUID().toString() else settings.collectionEpochId,
            generation=settings.generation+1,awaitingAccess=false,hasObservedAccess=enabled && allowed)
        if(!save(value)) return@withLock false
        if(!enabled) stopped(mutable.value.request,UsageAccess.OFF,UsageProblemCode.COLLECTION_OFF)
        true
    }
    suspend fun clearUsage():Boolean = control.withLock {
        version++
        if(!save(settings.copy(enabled=false,readFloorMs=clock().wallMs,generation=settings.generation+1,awaitingAccess=false))) return@withLock false
        captures.clear();lastClock=null
        stopped(mutable.value.request,UsageAccess.OFF,UsageProblemCode.COLLECTION_OFF)
        true
    }
    suspend fun select(request:UsageRequest)=read(request,false)
    suspend fun refresh(request:UsageRequest)=read(request,true)
    fun reportSettingsUnavailable() {
        mutable.value=mutable.value.copy(problem=UsageProblem(UsageProblemCode.SETTINGS_UNAVAILABLE,true),refresh=UsageRefresh.FAILED)
    }
    private suspend fun read(request:UsageRequest,force:Boolean) {
        val access=withContext(Dispatchers.IO){reader.access()}
        val ticket=control.withLock {
            val current=mutable.value
            if(!force && sameDay(current.request,request) && current.refresh==UsageRefresh.RUNNING) return@withLock null
            version++
            if(request.deviceId!=settings.deviceId) {
                mutable.value=UsagePanelState(request,UsageAccess.UNSUPPORTED,problem=UsageProblem(UsageProblemCode.UNSUPPORTED));return@withLock null
            }
            if(!settings.enabled) {stopped(request,UsageAccess.OFF,UsageProblemCode.COLLECTION_OFF);return@withLock null}
            if(access!=UsageAccess.GRANTED) {
                if(access==UsageAccess.NEEDS_ACCESS && settings.hasObservedAccess && !settings.awaitingAccess)
                    if(!save(settings.copy(awaitingAccess=true,generation=settings.generation+1))) return@withLock null
                stopped(request,access,when(access) { UsageAccess.USER_STORAGE_LOCKED -> UsageProblemCode.STORAGE_LOCKED; UsageAccess.NEEDS_ACCESS -> UsageProblemCode.ACCESS_REQUIRED; else -> UsageProblemCode.UNSUPPORTED })
                return@withLock null
            }
            if(settings.awaitingAccess) {
                if(!save(settings.copy(awaitingAccess=false,consentStartMs=maxOf(clock().wallMs,settings.readFloorMs),
                    collectionEpochId=UUID.randomUUID().toString(),generation=settings.generation+1))) return@withLock null
            }
            if(!settings.hasObservedAccess && !save(settings.copy(hasObservedAccess=true))) return@withLock null
            val day=request.elapsedRange()
            if(day==null) {mutable.value=UsagePanelState(request,access,problem=UsageProblem(UsageProblemCode.NO_ELAPSED_RANGE));return@withLock null}
            val begin=maxOf(settings.consentStartMs,settings.readFloorMs,processFloor,day.endMs-172_800_000L)
            if(begin>=day.endMs) {stopped(request,access,UsageProblemCode.BEFORE_ENABLED);return@withLock null}
            val cached=payload(request)
            if(!force && sameDay(current.request,request) && current.refresh!=UsageRefresh.FAILED && captures.containsKey(settings.collectionEpochId)
                && cached!=null && request.evaluatedAtMs-(cached.coverage.lastSuccessfulReadAtMs ?: 0) in 0..59_999) {
                mutable.value=current.copy(access=access);return@withLock null
            }
            mutable.value=UsagePanelState(request,access,if(cached==null) UsagePhase.LOADING else phase(cached),UsageRefresh.RUNNING,cached,null)
            Ticket(version,request,settings,UsageRange(begin,day.endMs),clock())
        } ?: return
        try {
            val result=reading.withLock {withContext(Dispatchers.IO) {
                reader.read(UsageReadRequest(ticket.range,ticket.settings.deviceId,ticket.settings.consentStartMs,ticket.settings.collectionEpochId,ticket.settings.generation))
            }}
            val labels=if(result is UsageReadResult.Events) withContext(Dispatchers.IO) {
                result.events.mapNotNull{it.packageName}.distinct().associateWith {reader.label(it)}
            } else emptyMap()
            val after=withContext(Dispatchers.IO){reader.access()}
            control.withLock {
                if(version!=ticket.version || settings.generation!=ticket.settings.generation) return@withLock
                if(after==UsageAccess.UNSUPPORTED || after==UsageAccess.OFF) {
                    stopped(request,after,if(after==UsageAccess.OFF) UsageProblemCode.COLLECTION_OFF else UsageProblemCode.UNSUPPORTED)
                    return@withLock
                }
                val actual=when(after) {
                    UsageAccess.GRANTED -> result
                    UsageAccess.NEEDS_ACCESS -> UsageReadResult.AccessRequired
                    UsageAccess.USER_STORAGE_LOCKED -> UsageReadResult.UserStorageLocked
                    else -> UsageReadResult.Unavailable
                }
                when(actual) {
                    is UsageReadResult.Events -> {
                        var replay=replayUsage(actual.events,ticket.range)
                        val oldClock=lastClock
                        if(oldClock!=null && (oldClock.bootCount!=ticket.clock.bootCount ||
                            abs((ticket.clock.wallMs-oldClock.wallMs)-(ticket.clock.elapsedMs-oldClock.elapsedMs))>2000)) {
                            val reason=if(oldClock.bootCount!=ticket.clock.bootCount) CoverageReason.REBOOT_UNKNOWN else CoverageReason.CLOCK_DISCONTINUITY
                            captures.replaceAll { _,capture -> capture.copy(replay=capture.replay.copy(intervals=capture.replay.intervals.filterNot{it.provisional})) }
                            replay=replay.copy(uncertainties=replay.uncertainties+CoverageUncertainty(ticket.range,reason))
                        }
                        val previous=captures[settings.collectionEpochId]
                        val regressed=previous?.replay?.intervals?.filterNot{it.provisional}?.any { interval ->
                            val overlap=intersectUsage(interval.range,ticket.range)
                            overlap!=null && unionDuration(replay.intervals.filter{it.packageName==interval.packageName}.map{it.range},overlap)<overlap.endMs-overlap.startMs
                        }==true
                        if(regressed) {failed(request,UsageProblemCode.SOURCE_REQUERY_INCOMPLETE);return@withLock}
                        captures[settings.collectionEpochId]=Capture(ticket.range,replay,labels,actual.checkedAtMs)
                        while(captures.size>128) captures.remove(captures.keys.first())
                        lastClock=ticket.clock
                        val data=payload(request)!!
                        mutable.value=UsagePanelState(request,UsageAccess.GRANTED,phase(data),UsageRefresh.IDLE,data,null)
                    }
                    UsageReadResult.AccessRequired -> {
                        if(!settings.awaitingAccess) save(settings.copy(awaitingAccess=true,generation=settings.generation+1))
                        stopped(request,UsageAccess.NEEDS_ACCESS,UsageProblemCode.ACCESS_REQUIRED)
                    }
                    UsageReadResult.UserStorageLocked -> stopped(request,UsageAccess.USER_STORAGE_LOCKED,UsageProblemCode.STORAGE_LOCKED)
                    UsageReadResult.Unavailable -> failed(request,UsageProblemCode.SOURCE_UNAVAILABLE)
                    is UsageReadResult.Failed -> failed(request,actual.code)
                }
            }
        } catch(e:CancellationException) {
            control.withLock {if(version==ticket.version) mutable.value=mutable.value.copy(refresh=UsageRefresh.IDLE)}
            throw e
        } catch(_:Exception) {
            control.withLock {if(version==ticket.version) failed(request,UsageProblemCode.QUERY_FAILED)}
        }
    }
    private fun phase(data:UsageDayData)=if(data.coverage.unreadRanges.isNotEmpty() || data.coverage.uncertainRanges.isNotEmpty()) UsagePhase.PARTIAL
        else if(data.apps.isEmpty()) UsagePhase.EMPTY else UsagePhase.READY
    private fun stopped(request:UsageRequest,access:UsageAccess,code:UsageProblemCode) {
        val reason=if(access==UsageAccess.OFF) CoverageReason.COLLECTION_STOPPED else if(access==UsageAccess.USER_STORAGE_LOCKED) CoverageReason.STORAGE_LOCKED else CoverageReason.ACCESS_UNVERIFIED
        val data=payload(request,reason)
        mutable.value=UsagePanelState(request,access,if(data==null) UsagePhase.UNAVAILABLE else UsagePhase.PARTIAL,UsageRefresh.IDLE,data,UsageProblem(code,access!=UsageAccess.OFF))
    }
    private fun failed(request:UsageRequest,code:UsageProblemCode) {
        val data=payload(request,if(code==UsageProblemCode.SOURCE_REQUERY_INCOMPLETE) CoverageReason.SOURCE_REQUERY_INCOMPLETE else CoverageReason.QUERY_FAILED)
        mutable.value=UsagePanelState(request,UsageAccess.GRANTED,if(data==null) UsagePhase.ERROR else UsagePhase.PARTIAL,UsageRefresh.FAILED,data,UsageProblem(code,true))
    }
    private fun payload(request:UsageRequest,extra:CoverageReason?=null):UsageDayData? {
        if(request.deviceId!=settings.deviceId) return null
        val range=request.elapsedRange() ?: return null
        val relevant=captures.values.filter {intersectUsage(it.range,range)!=null}
        if(relevant.isEmpty()) return null
        val read=mergeUsageRanges(relevant.mapNotNull{intersectUsage(it.range,range)})
        val unread=mutableListOf<CoverageGap>();var cursor=range.startMs
        for(part in read) {
            if(part.startMs>cursor) unread+=CoverageGap(UsageRange(cursor,part.startMs),if(cursor==range.startMs) CoverageReason.BEFORE_ENABLED else CoverageReason.COLLECTION_STOPPED)
            cursor=part.endMs
        }
        if(cursor<range.endMs) unread+=CoverageGap(UsageRange(cursor,range.endMs),CoverageReason.DELAYED_COLLECTION)
        val uncertainties=relevant.flatMap{it.replay.uncertainties}.mapNotNull { u->intersectUsage(u.range,range)?.let{u.copy(range=it)} }.distinct().toMutableList()
        extra?.let{uncertainties+=CoverageUncertainty(range,it)}
        val intervals=relevant.flatMap{it.replay.intervals}
        val labels=relevant.flatMap{it.labels.entries}.associate{it.key to it.value}
        val apps=intervals.groupBy{it.packageName}.mapNotNull { (name,values)->
            val duration=unionDuration(values.map{it.range},range)
            if(duration>0) AppUsageRow("android-package:$name",name,labels[name],duration) else null
        }.sortedWith(compareByDescending<AppUsageRow>{it.observedForegroundMs}.thenBy{it.packageName})
        val coverage=UsageCoverage(read,unread,uncertainties,relevant.maxOf{it.atMs},clock().wallMs,read.maxOf{it.endMs},processFloor,
            (unread.map{it.reason}+uncertainties.map{it.reason}).toSet())
        return UsageDayData(DeviceDescriptor(settings.deviceId),range,apps,unionDuration(intervals.map{it.range},range),coverage)
    }
}
