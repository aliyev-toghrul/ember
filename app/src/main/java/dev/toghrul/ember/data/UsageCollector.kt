package dev.toghrul.ember.data

import dev.toghrul.ember.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.abs

data class UsageCollectionResult(val access: UsageAccess,val problem: UsageProblem? = null)

/** One bounded OS query and one atomic archive commit, independent of any selected screen. */
class UsageCollector(private val reader: UsageReader,private val store: UsageStore,private val clock: () -> ClockReading) {
    private val reading=Mutex()

    suspend fun collect(evaluatedAtMs: Long = clock().wallMs): UsageCollectionResult = reading.withLock {
        try {
            var source=store.maintainRetention()
            if(!source.enabled) return@withLock stopped(UsageAccess.OFF)
            val access=reader.access()
            source=store.reconcileAccess(access,clock().wallMs)
            if(access!=UsageAccess.GRANTED) return@withLock stopped(access)
            if(!source.enabled) return@withLock stopped(UsageAccess.OFF)
            val observed=clock()
            val discontinuity=when {
                source.lastBootCount!=null && source.lastBootCount!=observed.bootCount -> CoverageReason.REBOOT_UNKNOWN
                source.lastWallMs!=null && source.lastElapsedMs!=null &&
                    (observed.elapsedMs<source.lastElapsedMs ||
                        abs((observed.wallMs-source.lastWallMs)-(observed.elapsedMs-source.lastElapsedMs))>2000) -> CoverageReason.CLOCK_DISCONTINUITY
                else -> null
            }
            var invalidated=emptySet<String>()
            if(discontinuity!=null) {
                val reset=store.invalidateReplay(source,discontinuity,observed)
                    ?: return@withLock UsageCollectionResult(reader.access())
                source=reset.source;invalidated=reset.episodes
            }
            val end=minOf(evaluatedAtMs,observed.wallMs)
            val floor=maxOf(source.consentStartMs,source.readFloorMs,source.retainedFromMs)
            val cursor=maxOf(source.processedThroughMs ?: floor,floor)
            if(end<=floor) return@withLock UsageCollectionResult(access,UsageProblem(UsageProblemCode.BEFORE_ENABLED,true))
            val cursorHour=Math.floorDiv(minOf(cursor,end),USAGE_HOUR_MS)*USAGE_HOUR_MS
            // Full-hour replacement needs a seed at its left edge, including on repeated current-hour reads.
            val budgetStart=maxOf(0,end-48*USAGE_HOUR_MS)
            val alignedBudget=if(budgetStart%USAGE_HOUR_MS==0L) budgetStart else (budgetStart/USAGE_HOUR_MS+1)*USAGE_HOUR_MS
            val begin=maxOf(floor,alignedBudget,maxOf(0,cursorHour-USAGE_HOUR_MS))
            if(begin>=end) return@withLock UsageCollectionResult(access)
            val seed=store.seedAt(begin,source.collectionEpochId)?.takeIf { validSeed(it,begin,source,observed) }
            val result=reader.read(UsageReadRequest(UsageRange(begin,end),source.deviceId,source.consentStartMs,source.collectionEpochId,source.generation))
            val after=reader.access()
            if(after!=UsageAccess.GRANTED) {
                store.reconcileAccess(after,clock().wallMs)
                return@withLock stopped(after)
            }
            if(result !is UsageReadResult.Events) {
                if(result==UsageReadResult.AccessRequired) store.reconcileAccess(UsageAccess.NEEDS_ACCESS,clock().wallMs)
                return@withLock when(result) {
                    UsageReadResult.AccessRequired -> stopped(UsageAccess.NEEDS_ACCESS)
                    UsageReadResult.UserStorageLocked -> stopped(UsageAccess.USER_STORAGE_LOCKED)
                    UsageReadResult.Unavailable -> UsageCollectionResult(after,UsageProblem(UsageProblemCode.SOURCE_UNAVAILABLE,true))
                    is UsageReadResult.Failed -> UsageCollectionResult(after,UsageProblem(result.code,true))
                    else -> error("Unreachable")
                }
            }
            if(result.checkedAtMs<end) return@withLock UsageCollectionResult(after,UsageProblem(UsageProblemCode.QUERY_FAILED,true))
            val windows=mutableListOf<UsageWindowCapture>()
            // Outside the bounded OS replay budget, retain terminal gaps rather than retrying forever.
            var position=maxOf(floor,minOf(cursorHour,cursor))
            while(position<begin) {
                val stop=minOf(begin,(position/USAGE_HOUR_MS+1)*USAGE_HOUR_MS)
                val range=UsageRange(position,stop)
                windows+=UsageWindowCapture(position/USAGE_HOUR_MS*USAGE_HOUR_MS,range,result.checkedAtMs,emptyList(),
                    ReplayResult(emptyList(),emptyList(),false),listOf(CoverageGap(range,CoverageReason.DELAYED_COLLECTION)))
                position=stop
            }
            var frame=seed?.state ?: ReplayFrontier()
            var context=seed
            val hourlyEvents=result.events.groupBy { Math.floorDiv(it.timestampMs,USAGE_HOUR_MS)*USAGE_HOUR_MS }
            position=begin
            while(position<end) {
                val stop=minOf(end,(position/USAGE_HOUR_MS+1)*USAGE_HOUR_MS)
                val range=UsageRange(position,stop)
                var replay=replayUsage(hourlyEvents[position/USAGE_HOUR_MS*USAGE_HOUR_MS].orEmpty(),range,frame)
                if(discontinuity!=null) replay=replay.copy(uncertainties=replay.uncertainties+CoverageUncertainty(range,discontinuity))
                windows+=UsageWindowCapture(position/USAGE_HOUR_MS*USAGE_HOUR_MS,range,result.checkedAtMs,listOf(range),replay,seed=context)
                frame=replay.frontier
                context=UsageStoredFrontier(frame,stop,observed.bootCount,observed.wallMs,observed.elapsedMs,source.collectionEpochId,source.generation)
                position=stop
            }
            // Access is checked directly before persistence as well as after the platform read.
            val beforeCommit=reader.access()
            if(beforeCommit!=UsageAccess.GRANTED) {
                store.reconcileAccess(beforeCommit,clock().wallMs);return@withLock stopped(beforeCommit)
            }
            val commitClock=clock()
            val interrupted=when {
                commitClock.bootCount!=observed.bootCount -> CoverageReason.REBOOT_UNKNOWN
                commitClock.elapsedMs<observed.elapsedMs ||
                    abs((commitClock.wallMs-observed.wallMs)-(commitClock.elapsedMs-observed.elapsedMs))>2000 -> CoverageReason.CLOCK_DISCONTINUITY
                else -> null
            }
            if(interrupted!=null) {
                store.invalidateReplay(source,interrupted,commitClock)
                return@withLock UsageCollectionResult(beforeCommit,UsageProblem(UsageProblemCode.QUERY_FAILED,true))
            }
            val committed=store.replaceWindows(UsageWindowBatch(source.deviceId,source.collectionEpochId,windows,maxOf(cursor,end),
                context.takeIf { end>=cursor },invalidatedEpisodes=invalidated,
                invalidationReason=discontinuity ?: CoverageReason.REBOOT_UNKNOWN),source.generation,source.revision)
            UsageCollectionResult(beforeCommit,when {
                committed==UsageCommitResult.Stale -> UsageProblem(UsageProblemCode.STORE_FAILED,true)
                committed is UsageCommitResult.Applied && committed.qualified -> UsageProblem(UsageProblemCode.SOURCE_REQUERY_INCOMPLETE,true)
                else -> null
            })
        } catch(e: CancellationException) { throw e }
        catch(_: IllegalArgumentException) { UsageCollectionResult(reader.access(),UsageProblem(UsageProblemCode.STORE_FAILED,true)) }
        catch(_: IllegalStateException) { UsageCollectionResult(reader.access(),UsageProblem(UsageProblemCode.STORE_FAILED,true)) }
        catch(_: Exception) { UsageCollectionResult(reader.access(),UsageProblem(UsageProblemCode.QUERY_FAILED,true)) }
    }

    private fun validSeed(seed: UsageStoredFrontier,atMs: Long,source: UsageSourceRecord,observed: ClockReading): Boolean =
        seed.atMs==atMs && seed.atMs>=maxOf(source.consentStartMs,source.readFloorMs,source.retainedFromMs) &&
            seed.collectionEpochId==source.collectionEpochId && seed.generation==source.generation &&
            seed.algorithmVersion==USAGE_ARCHIVE_ALGORITHM && seed.bootCount==observed.bootCount &&
            observed.elapsedMs>=seed.elapsedMs && abs((observed.wallMs-seed.wallMs)-(observed.elapsedMs-seed.elapsedMs))<=2000 &&
            seed.state.open.size<=256 && seed.state.open.all { it.startMs>=source.consentStartMs && it.startMs<=atMs }

    private fun stopped(access: UsageAccess)=UsageCollectionResult(access,UsageProblem(when(access) {
        UsageAccess.OFF -> UsageProblemCode.COLLECTION_OFF
        UsageAccess.NEEDS_ACCESS -> UsageProblemCode.ACCESS_REQUIRED
        UsageAccess.USER_STORAGE_LOCKED -> UsageProblemCode.STORAGE_LOCKED
        else -> UsageProblemCode.UNSUPPORTED
    },access!=UsageAccess.OFF))
}
