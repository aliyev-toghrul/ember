package dev.toghrul.ember.data

import androidx.room.withTransaction
import dev.toghrul.ember.domain.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import java.util.UUID

/** UTC windows and source control share Room's transaction; core snapshots never contain usage. */
class UsageStore(private val db: EmberDatabase,private val deviceId: String,private val clock: () -> ClockReading) {
    private val dao get() = db.usageDao()
    private val json = Json { encodeDefaults = true }

    suspend fun ensureLocal(legacy: UsageSettings): UsageSourceRecord = db.withTransaction {
        require(legacy.deviceId==deviceId && deviceId.isNotBlank())
        dao.localSource()?.let { require(it.deviceId==deviceId);return@withTransaction it }
        require(dao.source(deviceId)==null) { "A foreign source cannot become this phone" }
        val source = UsageSourceRecord(deviceId,localSlot=1,generation=legacy.generation,
            collectionEpochId=legacy.collectionEpochId,enabled=legacy.enabled,consentStartMs=legacy.consentStartMs,
            readFloorMs=legacy.readFloorMs,awaitingAccess=legacy.awaitingAccess,hasObservedAccess=legacy.hasObservedAccess,
            retainedFromMs=maxOf(legacy.consentStartMs,legacy.readFloorMs))
        dao.saveSource(source);source
    }
    suspend fun source(): UsageSourceRecord = requireNotNull(dao.source(deviceId)) { "Usage source not initialized" }
    fun changes()=dao.observeSource(deviceId).filterNotNull().distinctUntilChanged()
    /** The OS permission and the user's collection choice are separate controls. */
    suspend fun reconcileAccess(access: UsageAccess,atMs: Long): UsageSourceRecord = db.withTransaction {
        val old=source()
        if(!old.enabled) return@withTransaction old
        val next=when {
            access==UsageAccess.NEEDS_ACCESS && old.hasObservedAccess && !old.awaitingAccess ->
                old.copy(awaitingAccess=true,generation=Math.addExact(old.generation,1),frontierJson=null)
            access==UsageAccess.GRANTED && old.awaitingAccess ->
                old.copy(awaitingAccess=false,hasObservedAccess=true,generation=Math.addExact(old.generation,1),
                    collectionEpochId=UUID.randomUUID().toString(),consentStartMs=maxOf(atMs,old.readFloorMs,old.processedThroughMs ?: 0),
                    processedThroughMs=null,frontierJson=null,provisionalFloorMs=0,replayResetReason=null)
            access==UsageAccess.GRANTED && !old.hasObservedAccess -> old.copy(hasObservedAccess=true)
            else -> old
        }
        if(next==old) old else next.copy(revision=Math.addExact(old.revision,1)).also { dao.saveSource(it) }
    }
    /** Expired history is pruned even when collection is off or no new events arrive. */
    suspend fun maintainRetention(): UsageSourceRecord = db.withTransaction {
        prune()
        val old=source();val cutoff=maxOf(0,Math.floorDiv(clock().wallMs,USAGE_HOUR_MS)*USAGE_HOUR_MS-30*24*USAGE_HOUR_MS)
        val cursor=old.processedThroughMs ?: maxOf(old.consentStartMs,old.readFloorMs)
        if(cursor>=cutoff) old else old.copy(processedThroughMs=cutoff,frontierJson=null,
            retainedFromMs=maxOf(old.retainedFromMs,cutoff),revision=Math.addExact(old.revision,1)).also { dao.saveSource(it) }
    }
    /** Boundary context, never a frontier from the right edge of a re-read. */
    suspend fun seedAt(atMs: Long,epoch: String): UsageStoredFrontier? = db.withTransaction {
        val windows=dao.windows(deviceId,maxOf(0,atMs-1),Math.addExact(atMs,1)).filter { it.collectionEpochId==epoch }
        windows.firstOrNull { it.effectiveStartMs==atMs }?.let { metadata(it).seed }
            ?: windows.firstOrNull { it.effectiveEndMs==atMs }?.let { metadata(it).frontierContext }
    }
    suspend fun invalidateReplay(expected: UsageSourceRecord,reason: CoverageReason,observed: ClockReading): UsageReplayInvalidation? = db.withTransaction {
        val old=source()
        if(old.generation!=expected.generation || old.revision!=expected.revision || !old.enabled) return@withTransaction null
        val revision=Math.addExact(old.revision,1)
        val episodes=dao.provisionalIntervals(deviceId).map { it.episodeId }.toSet()
        revisePriorEpisodes(UsageWindowBatch(deviceId,old.collectionEpochId,emptyList(),old.processedThroughMs ?: old.consentStartMs,
            null,invalidateProvisional=true,invalidationReason=reason),revision)
        val updated=old.copy(revision=revision,generation=Math.addExact(old.generation,1),frontierJson=null,
            lastBootCount=observed.bootCount,lastWallMs=observed.wallMs,lastElapsedMs=observed.elapsedMs,
            provisionalFloorMs=maxOf(old.provisionalFloorMs,observed.wallMs,old.processedThroughMs ?: 0),replayResetReason=reason.name)
        dao.saveSource(updated);UsageReplayInvalidation(updated,episodes)
    }
    suspend fun setCollectionEnabled(enabled: Boolean,atMs: Long): UsageSourceRecord = db.withTransaction {
        val old=source();require(old.localSlot==1)
        if(old.enabled==enabled) return@withTransaction old
        val start=maxOf(atMs,old.readFloorMs,old.processedThroughMs ?: 0)
        val firstCapture=enabled && dao.windowCount(deviceId)==0
        val updated=old.copy(enabled=enabled,generation=Math.addExact(old.generation,1),revision=Math.addExact(old.revision,1),
            collectionEpochId=if(enabled) UUID.randomUUID().toString() else old.collectionEpochId,
            consentStartMs=if(enabled) start else old.consentStartMs,awaitingAccess=false,hasObservedAccess=false,
            frontierJson=null,processedThroughMs=if(enabled) null else old.processedThroughMs,
            retainedFromMs=if(firstCapture) maxOf(old.retainedFromMs,start) else old.retainedFromMs,
            provisionalFloorMs=if(enabled) 0 else old.provisionalFloorMs,replayResetReason=if(enabled) null else old.replayResetReason)
        dao.saveSource(updated);updated
    }
    suspend fun clearUsage(atMs: Long): UsageSourceRecord = db.withTransaction {
        val old=source();val floor=maxOf(atMs,old.readFloorMs,old.processedThroughMs ?: 0)
        dao.clearWindows(deviceId)
        val updated=old.copy(enabled=false,generation=Math.addExact(old.generation,1),revision=Math.addExact(old.revision,1),
            collectionEpochId="none",consentStartMs=floor,readFloorMs=floor,retainedFromMs=floor,
            processedThroughMs=null,frontierJson=null,awaitingAccess=false,hasObservedAccess=false,
            lastSuccessfulReadAtMs=null,lastCheckedAtMs=null,lastBootCount=null,lastWallMs=null,lastElapsedMs=null,lastProblem=null,
            provisionalFloorMs=0,replayResetReason=null)
        dao.saveSource(updated);updated
    }

    suspend fun replaceWindows(candidate: UsageWindowBatch,expectedGeneration: Long,expectedRevision: Long): UsageCommitResult = db.withTransaction {
        val old=source()
        if(!old.enabled || old.localSlot!=1 || old.generation!=expectedGeneration || old.revision!=expectedRevision ||
            candidate.deviceId!=deviceId || candidate.collectionEpochId!=old.collectionEpochId) return@withTransaction UsageCommitResult.Stale
        require(candidate.windows.size<=10_000 && candidate.windows.map { it.windowStartMs }.distinct().size==candidate.windows.size)
        require(candidate.windows.sumOf { it.replay.intervals.size.toLong() }<=100_000)
        val priorInvalid=if(candidate.invalidateProvisional) dao.provisionalIntervals(deviceId).map { it.episodeId }.toSet() else emptySet()
        val prepared=normalizeCandidate(candidate.copy(invalidatedEpisodes=candidate.invalidatedEpisodes+priorInvalid),old)
        val previousCursor=old.processedThroughMs ?: maxOf(old.consentStartMs,old.readFloorMs)
        require(prepared.processedThroughMs>=previousCursor) { "Attempt cursor cannot move backwards" }
        require(prepared.windows.all { it.range.endMs<=prepared.processedThroughMs })
        require(prepared.windows.sumOf { it.replay.intervals.size.toLong() }<=100_000)
        if(prepared.processedThroughMs>previousCursor) {
            val progress=UsageRange(previousCursor,prepared.processedThroughMs)
            require(unionDuration(prepared.windows.map { it.range },progress)==progress.endMs-progress.startMs) {
                "Cursor progress requires terminal window results, including explicit gaps"
            }
        }
        prepared.frontier?.let { require(it.generation==old.generation && it.collectionEpochId==old.collectionEpochId &&
            it.atMs==prepared.processedThroughMs && it.algorithmVersion==USAGE_ARCHIVE_ALGORITHM && it.state.open.size<=256) }
        val revision=Math.addExact(old.revision,1)
        revisePriorEpisodes(prepared,revision)
        val existing=dao.windowSpans(deviceId,0,Long.MAX_VALUE)
        val effective=existing.filterNot { it.collectionEpochId==prepared.collectionEpochId && prepared.windows.any { c -> c.windowStartMs==it.windowStartMs } }
            .map { UsageRange(it.effectiveStartMs,it.effectiveEndMs) } + prepared.windows.map { it.range }
        val sorted=effective.sortedBy { it.startMs }
        require(sorted.zipWithNext().none { (a,b) -> a.endMs>b.startMs }) { "Source windows overlap" }
        var qualified=false
        val successfulCaptures=mutableListOf<Long>()
        for(window in prepared.windows) {
            validate(window,old)
            val prior=existing.firstOrNull { it.collectionEpochId==old.collectionEpochId && it.windowStartMs==window.windowStartMs }
                ?.let { dao.window(deviceId,it.collectionEpochId,it.windowStartMs) }
            val priorIntervals=if(prior==null) emptyList() else dao.windowIntervals(deviceId,old.collectionEpochId,window.windowStartMs)
            val closed=priorIntervals.filterNot { it.provisional }
            val regressed=closed.any { item ->
                val range=UsageRange(item.startMs,item.endMs)
                unionDuration(window.replay.intervals.filter { !it.provisional && it.episodeId==item.episodeId }.map { it.range },range)<item.endMs-item.startMs
            }
            if(regressed && prior!=null) {
                // Preserve closed evidence, record a terminal incomplete attempt, and let the cursor progress.
                val previous=metadata(prior)
                val retainedRange=UsageRange(minOf(prior.effectiveStartMs,window.range.startMs),maxOf(prior.effectiveEndMs,window.range.endMs))
                val uncertainty=(previous.uncertainRanges+CoverageUncertainty(retainedRange,CoverageReason.SOURCE_REQUERY_INCOMPLETE)).distinct()
                val newClosed=window.replay.intervals.filterNot { it.provisional }
                val retainedRead=mergeUsageRanges(previous.readRanges+newClosed.map { it.range })
                val retainedGaps=missingRanges(retainedRange,retainedRead).map { gap -> CoverageGap(gap,
                    previous.unreadRanges.firstOrNull { it.range.startMs<=gap.startMs && it.range.endMs>=gap.endMs }?.reason
                        ?: CoverageReason.SOURCE_REQUERY_INCOMPLETE) }
                require(retainedRead.size<=64 && retainedGaps.size<=64) { "Usage coverage fragment budget exceeded" }
                val extendedRead=newClosed.any { unionDuration(previous.readRanges,it.range)<it.range.endMs-it.range.startMs }
                val capturedAt=if(extendedRead) maxOf(prior.capturedAtMs,window.capturedAtMs) else prior.capturedAtMs
                dao.saveWindow(prior.copy(effectiveStartMs=retainedRange.startMs,effectiveEndMs=retainedRange.endMs,
                    capturedAtMs=capturedAt,checkedAtMs=window.checkedAtMs,sourceRevision=revision,
                    metadataJson=json.encodeToString(previous.copy(readRanges=retainedRead,unreadRanges=retainedGaps,seed=null,
                        uncertainRanges=boundedUncertainty(uncertainty,retainedRange),frontier=ReplayFrontier(),frontierContext=null))))
                // A backward wall-clock re-read can also contain new closed evidence inside
                // an already retained span. Keep that evidence without trusting its continuation.
                dao.saveIntervals(newClosed.map {
                    UsageIntervalRecord(deviceId,old.collectionEpochId,window.windowStartMs,it.episodeId,it.range.startMs,it.range.endMs,it.packageName,false)
                })
                if(extendedRead) successfulCaptures+=capturedAt
                qualified=true;continue
            }
            val meta=UsageWindowMetadata(mergeUsageRanges(window.readRanges),window.unreadRanges,
                boundedUncertainty(window.replay.uncertainties,window.range),window.seed,window.replay.frontier,
                prepared.frontier?.copy(state=window.replay.frontier,atMs=window.range.endMs))
            val encoded=json.encodeToString(meta);require(encoded.toByteArray().size<=524_288)
            dao.clearWindowIntervals(deviceId,old.collectionEpochId,window.windowStartMs)
            dao.saveWindow(UsageWindowRecord(deviceId,old.collectionEpochId,window.windowStartMs,window.range.startMs,window.range.endMs,
                window.capturedAtMs,window.checkedAtMs,revision,old.generation,window.algorithmVersion,encoded))
            val intervals=window.replay.intervals.distinct().map { item ->
                UsageIntervalRecord(deviceId,old.collectionEpochId,window.windowStartMs,item.episodeId,item.range.startMs,item.range.endMs,item.packageName,item.provisional)
            }
            dao.insertIntervals(intervals)
            if(window.readRanges.isNotEmpty()) successfulCaptures+=window.capturedAtMs
        }
        val next=old.copy(revision=revision,generation=if(qualified) Math.addExact(old.generation,1) else old.generation,
            processedThroughMs=maxOf(old.processedThroughMs ?: 0,prepared.processedThroughMs),
            frontierJson=if(qualified) null else prepared.frontier?.let { json.encodeToString(it) },
            lastSuccessfulReadAtMs=(successfulCaptures+listOfNotNull(old.lastSuccessfulReadAtMs)).maxOrNull(),
            lastCheckedAtMs=prepared.windows.maxOfOrNull { it.checkedAtMs } ?: old.lastCheckedAtMs,
            lastBootCount=prepared.frontier?.bootCount ?: old.lastBootCount,lastWallMs=prepared.frontier?.wallMs ?: old.lastWallMs,
            lastElapsedMs=prepared.frontier?.elapsedMs ?: old.lastElapsedMs,
            lastProblem=if(qualified) UsageProblemCode.SOURCE_REQUERY_INCOMPLETE.name else null)
        dao.saveSource(next)
        prune()
        UsageCommitResult.Applied(source().revision,qualified)
    }

    private fun closedEndpoints(batch: UsageWindowBatch): Map<String,Long> = buildMap {
        for(window in batch.windows) {
            for((id,end) in window.replay.closedEpisodes) put(id,maxOf(get(id) ?: Long.MIN_VALUE,end))
            for(interval in window.replay.intervals) if(!interval.provisional)
                put(interval.episodeId,maxOf(get(interval.episodeId) ?: Long.MIN_VALUE,interval.range.endMs))
        }
    }

    /** A later close/startup revises earlier hourly tails in the same atomic batch too. */
    private fun normalizeCandidate(batch: UsageWindowBatch,source: UsageSourceRecord): UsageWindowBatch {
        // Persist a conservative cutoff, rather than an unbounded list of private episode IDs.
        // Old open guesses must stay suppressed across cancellation, restart and overlapping reads.
        val blocked=batch.windows.flatMap { it.replay.frontier.open+it.seed?.state?.open.orEmpty() }
            .filter { it.startMs<source.provisionalFloorMs }.map { usageEpisodeId(it) }.toSet()
        val invalid=batch.invalidatedEpisodes+batch.windows.flatMap { it.replay.invalidatedEpisodes }+blocked
        val resetReason=source.replayResetReason?.let { CoverageReason.valueOf(it) } ?: batch.invalidationReason
        val closed=closedEndpoints(batch)
        fun frame(value: ReplayFrontier,atMs: Long): ReplayFrontier {
            val removedInvalid=value.open.any { usageEpisodeId(it) in invalid }
            return value.copy(known=value.known && !removedInvalid,
                open=value.open.filterNot { item -> val id=usageEpisodeId(item);id in invalid || closed[id]?.let { it<=atMs }==true })
        }
        val windows=batch.windows.map { window ->
            val replay=window.replay
            val discarded=replay.intervals.filter { it.provisional && it.episodeId in invalid }
            val intervals=replay.intervals.mapNotNull { item ->
                if(!item.provisional) item
                else if(item.episodeId in invalid) null
                else if(item.episodeId in closed) {
                    val end=closed.getValue(item.episodeId)
                    if(end>item.range.startMs) item.copy(range=UsageRange(item.range.startMs,minOf(item.range.endMs,end)),provisional=false) else null
                } else item
            }.distinct()
            val uncertain=replay.uncertainties.filterNot { u ->
                u.reason==CoverageReason.OPEN_INTERVAL && (u.episodeId in invalid || u.episodeId in closed)
            }+discarded.map { CoverageUncertainty(it.range,resetReason,it.packageName,it.episodeId) }+
                listOfNotNull(if(source.provisionalFloorMs>window.range.startMs)
                    CoverageUncertainty(UsageRange(window.range.startMs,minOf(window.range.endMs,source.provisionalFloorMs)),resetReason) else null)
            val next=frame(replay.frontier,window.range.endMs)
            window.copy(seed=window.seed?.let { it.copy(state=frame(it.state,it.atMs)) },
                replay=replay.copy(intervals=intervals,uncertainties=uncertain.distinct(),knownAtEnd=next.known,frontier=next))
        }
        return batch.copy(windows=windows,frontier=batch.frontier?.let { it.copy(state=frame(it.state,it.atMs)) })
    }

    private fun validate(window: UsageWindowCapture,source: UsageSourceRecord) {
        require(window.windowStartMs>=0 && window.windowStartMs%USAGE_HOUR_MS==0L)
        val nominalEnd=Math.addExact(window.windowStartMs,USAGE_HOUR_MS)
        require(window.range.startMs>=maxOf(window.windowStartMs,source.consentStartMs,source.readFloorMs) && window.range.endMs<=nominalEnd)
        require(window.capturedAtMs>=0 && window.checkedAtMs>=window.range.endMs && window.checkedAtMs>=window.capturedAtMs)
        require(window.readRanges.all { it.endMs<=window.capturedAtMs })
        require(window.algorithmVersion==USAGE_ARCHIVE_ALGORITHM && window.readRanges.size<=64 && window.unreadRanges.size<=64)
        require(window.readRanges.all { intersectUsage(it,window.range)==it })
        require(window.unreadRanges.all { intersectUsage(it.range,window.range)==it.range && window.readRanges.none { r -> intersectUsage(r,it.range)!=null } })
        require(window.replay.frontier.open.size<=256 && window.replay.intervals.size<=100_000)
        require(window.replay.uncertainties.all { intersectUsage(it.range,window.range)==it.range })
        window.replay.intervals.forEach {
            require(it.packageName.isNotBlank() && it.packageName.length<=512 && it.episodeId.matches(Regex("[a-f0-9]{64}")))
            require(intersectUsage(it.range,window.range)==it.range && unionDuration(window.readRanges,it.range)==it.range.endMs-it.range.startMs)
        }
    }
    private fun boundedUncertainty(values: List<CoverageUncertainty>,range: UsageRange): List<CoverageUncertainty> =
        if(values.size<=64) values else listOf(CoverageUncertainty(range,CoverageReason.OS_HISTORY_UNKNOWN))
    private fun missingRanges(range: UsageRange,read: List<UsageRange>): List<UsageRange> = buildList {
        var cursor=range.startMs
        for(part in read) { if(cursor<part.startMs) add(UsageRange(cursor,part.startMs));cursor=maxOf(cursor,part.endMs) }
        if(cursor<range.endMs) add(UsageRange(cursor,range.endMs))
    }
    private fun metadata(window: UsageWindowRecord): UsageWindowMetadata {
        require(window.metadataJson.toByteArray().size<=524_288)
        return json.decodeFromString<UsageWindowMetadata>(window.metadataJson)
    }
    private suspend fun revisePriorEpisodes(candidate: UsageWindowBatch,revision: Long) {
        val provisional=dao.provisionalIntervals(deviceId)
        if(provisional.isEmpty()) return
        val closedEnds=closedEndpoints(candidate)
        val invalidated=candidate.invalidatedEpisodes+candidate.windows.flatMap { it.replay.invalidatedEpisodes }
        val affected=provisional.filter { row -> candidate.invalidateProvisional ||
            (row.collectionEpochId==candidate.collectionEpochId && (row.episodeId in invalidated || row.episodeId in closedEnds)) }
        if(affected.isEmpty()) return
        for((key,rows) in affected.groupBy { it.collectionEpochId to it.episodeId }) {
            dao.deleteProvisionalEpisode(deviceId,key.first,key.second)
            if(!candidate.invalidateProvisional && key.second !in invalidated) {
                val end=closedEnds.getValue(key.second)
                dao.saveIntervals(rows.filter { it.startMs<end }.map { it.copy(endMs=minOf(it.endMs,end),provisional=false) })
            }
        }
        for((key,rows) in affected.groupBy { it.collectionEpochId to it.windowStartMs }) {
            val window=requireNotNull(dao.window(deviceId,key.first,key.second));val previous=metadata(window)
            val changed=rows.map { it.episodeId }.toSet()
            val discarded=rows.filter { candidate.invalidateProvisional || it.episodeId in invalidated }
            val uncertain=previous.uncertainRanges.filterNot { it.reason==CoverageReason.OPEN_INTERVAL && it.episodeId in changed }+
                discarded.map { CoverageUncertainty(UsageRange(it.startMs,it.endMs),candidate.invalidationReason,it.packageName,it.episodeId) }
            fun revise(frame: ReplayFrontier): ReplayFrontier = if(discarded.isNotEmpty()) ReplayFrontier() else frame.copy(
                open=frame.open.filterNot { activity -> closedEnds[usageEpisodeId(activity)]?.let { it<=window.effectiveEndMs }==true })
            val updated=previous.copy(seed=previous.seed?.let { it.copy(state=revise(it.state)) },
                uncertainRanges=boundedUncertainty(uncertain,UsageRange(window.effectiveStartMs,window.effectiveEndMs)),
                frontier=revise(previous.frontier),frontierContext=previous.frontierContext?.let { it.copy(state=revise(it.state)) })
            dao.saveWindow(window.copy(sourceRevision=revision,metadataJson=json.encodeToString(updated)))
        }
    }

    private suspend fun prune() {
        val currentHour=Math.floorDiv(clock().wallMs,USAGE_HOUR_MS)*USAGE_HOUR_MS
        val cutoff=maxOf(0,currentHour-30*24*USAGE_HOUR_MS)
        var total=dao.totalWindowCount()
        val counts=dao.intervalCounts().associate { it.deviceId to it.count }.toMutableMap()
        val changed=mutableSetOf<String>()
        for(window in dao.completedWindows(currentHour)) {
            val over=total>10_000 || counts.getOrDefault(window.deviceId,0)>100_000
            if(window.effectiveEndMs<=cutoff || over) {
                val removed=dao.windowIntervalCount(window.deviceId,window.collectionEpochId,window.windowStartMs)
                dao.deleteWindow(window.deviceId,window.collectionEpochId,window.windowStartMs)
                total--;counts[window.deviceId]=counts.getOrDefault(window.deviceId,0)-removed;changed+=window.deviceId
            }
        }
        check(total<=10_000 && counts.values.all { it<=100_000 }) { "Usage storage budget exceeded" }
        for(device in changed) {
            val source=requireNotNull(dao.source(device))
            val first=dao.firstRetained(device) ?: maxOf(source.retainedFromMs,cutoff)
            dao.saveSource(source.copy(retainedFromMs=maxOf(source.retainedFromMs,first),revision=Math.addExact(source.revision,1)))
        }
    }

    suspend fun readDay(request: UsageRequest): UsageDayData? = db.withTransaction {
        if(request.deviceId!=deviceId) return@withTransaction null
        val range=request.elapsedRange() ?: return@withTransaction null
        prune()
        val source=source();val windows=dao.windows(deviceId,range.startMs,range.endMs)
        if(windows.isEmpty()) return@withTransaction null
        val records=dao.intervals(deviceId,range.startMs,range.endMs)
        val windowMeta=windows.map { it to metadata(it) }
        val read=mergeUsageRanges(windowMeta.flatMap { it.second.readRanges }.mapNotNull { intersectUsage(it,range) })
        val uncertain=windowMeta.flatMap { it.second.uncertainRanges }.mapNotNull { u -> intersectUsage(u.range,range)?.let { u.copy(range=it) } }
        val explicit=windowMeta.flatMap { it.second.unreadRanges }.mapNotNull { gap -> intersectUsage(gap.range,range)?.let { gap.copy(range=it) } }
        val missing=mutableListOf<UsageRange>();var cursor=range.startMs
        for(part in read) { if(cursor<part.startMs) missing+=UsageRange(cursor,part.startMs);cursor=maxOf(cursor,part.endMs) }
        if(cursor<range.endMs) missing+=UsageRange(cursor,range.endMs)
        val gaps=mutableListOf<CoverageGap>()
        for(gap in missing) {
            val boundaries=(listOf(gap.startMs,gap.endMs,source.retainedFromMs,source.consentStartMs)+
                explicit.flatMap { listOf(it.range.startMs,it.range.endMs) }+
                windows.flatMap { listOf(it.effectiveStartMs,it.effectiveEndMs) }).filter { it>=gap.startMs && it<=gap.endMs }.distinct().sorted()
            for((start,end) in boundaries.zipWithNext()) {
                val exact=explicit.firstOrNull { it.range.startMs<=start && it.range.endMs>=end }?.reason
                val prior=windows.filter { it.effectiveEndMs<=start }.maxByOrNull { it.effectiveEndMs }
                val next=windows.filter { it.effectiveStartMs>=end }.minByOrNull { it.effectiveStartMs }
                val reason=exact ?: when {
                    end<=source.retainedFromMs && source.retainedFromMs>source.consentStartMs -> CoverageReason.RETENTION_PRUNED
                    end<=minOf(source.retainedFromMs,source.consentStartMs) -> CoverageReason.BEFORE_ENABLED
                    prior!=null && next!=null && prior.collectionEpochId!=next.collectionEpochId -> CoverageReason.COLLECTION_STOPPED
                    !source.enabled && end==range.endMs -> CoverageReason.COLLECTION_STOPPED
                    else -> CoverageReason.DELAYED_COLLECTION
                }
                val last=gaps.lastOrNull()
                if(last!=null && last.reason==reason && last.range.endMs==start) gaps[gaps.lastIndex]=last.copy(range=UsageRange(last.range.startMs,end))
                else gaps+=CoverageGap(UsageRange(start,end),reason)
            }
        }
        val apps=records.groupBy { it.packageName }.map { (name,items) ->
            AppUsageRow(name,name,null,unionDuration(items.map { UsageRange(it.startMs,it.endMs) },range))
        }.filter { it.observedForegroundMs>0 }.sortedWith(compareByDescending<AppUsageRow> { it.observedForegroundMs }.thenBy { it.appId })
        val coverage=UsageCoverage(read,gaps,uncertain,windowMeta.filter { it.second.readRanges.isNotEmpty() }.maxOfOrNull { it.first.capturedAtMs },request.evaluatedAtMs,
            read.maxOfOrNull { it.endMs },source.retainedFromMs,(gaps.map { it.reason }+uncertain.map { it.reason }).toSet())
        UsageDayData(source.descriptor(),range,apps,unionDuration(records.map { UsageRange(it.startMs,it.endMs) },range),coverage)
    }

    /** One consistent archive snapshot. Encoding and destination IO happen after this transaction. */
    suspend fun exportSnapshot(selected: UsageRange): UsageExport = db.withTransaction {
        prune()
        val source=source()
        val windows=dao.windowSpans(deviceId,selected.startMs,selected.endMs)
        require(windows.size<=10_000) { "Usage export has too many windows." }
        val intervals=dao.intervals(deviceId,selected.startMs,selected.endMs)
        require(intervals.size<=UsageExportCodec.MAX_INTERVALS) { "Usage export exceeds 100,000 intervals." }
        val grouped=intervals.groupBy { it.collectionEpochId to it.windowStartMs }
        val exported=windows.map { key ->
            // Keep large private replay payloads scoped to one window while building the portable snapshot.
            val window=requireNotNull(dao.window(deviceId,key.collectionEpochId,key.windowStartMs))
            val range=requireNotNull(intersectUsage(UsageRange(window.effectiveStartMs,window.effectiveEndMs),selected))
            val meta=metadata(window)
            UsageExportWindow(window.collectionEpochId,window.windowStartMs,range,window.capturedAtMs,window.checkedAtMs,
                window.sourceRevision,window.algorithmVersion,
                meta.readRanges.mapNotNull { intersectUsage(it,range) },
                meta.unreadRanges.mapNotNull { gap -> intersectUsage(gap.range,range)?.let { gap.copy(range=it) } },
                meta.uncertainRanges.mapNotNull { u -> intersectUsage(u.range,range)?.let { UsageExportUncertainty(it,u.reason,u.appId) } },
                grouped[window.collectionEpochId to window.windowStartMs].orEmpty().mapNotNull { row ->
                    intersectUsage(UsageRange(row.startMs,row.endMs),range)?.let { UsageExportInterval(row.packageName,it,row.provisional) }
                })
        }
        UsageExport(exportedAtMs=clock().wallMs,selectedRange=selected,sources=listOf(UsageExportSource(
            source.deviceId,source.displayName,source.kind,source.collectorId,source.metricId,source.revision,source.retainedFromMs,exported)))
    }

}
