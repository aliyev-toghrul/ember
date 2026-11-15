package dev.toghrul.ember.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class UsageStoreTest {
    private lateinit var db: EmberDatabase
    private lateinit var store: UsageStore
    private var now = ClockReading(100,100,1)
    @Before fun setup() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, EmberDatabase::class.java).build()
        store = UsageStore(db, "phone") { now }
        store.ensureLocal(UsageSettings("phone", enabled = true, consentStartMs = 10, collectionEpochId = "epoch"))
        Unit
    }
    @After fun close() { db.close() }
    private fun request(end: Long) = UsageRequest("view","phone",LocalDate.of(1970,1,1),"UTC",end)
    private fun batch(source: UsageSourceRecord, start: Long = 10, end: Long = 100, name: String = "app"): UsageWindowBatch {
        now = ClockReading(end,end,1)
        val range = UsageRange(start,end)
        val replay = replayUsage(listOf(UsageEvent(start,null,null,UsageEventType.STARTUP),
            UsageEvent(start+10,name,"Main",UsageEventType.RESUME), UsageEvent(end-20,name,"Main",UsageEventType.PAUSE)),range)
        return UsageWindowBatch(source.deviceId,source.collectionEpochId,
            listOf(UsageWindowCapture(Math.floorDiv(start,3_600_000L)*3_600_000L,range,end,listOf(range),replay)),end,
            UsageStoredFrontier(replay.frontier,end,1,end,end,source.collectionEpochId,source.generation))
    }

    @Test fun retriesReplaceRatherThanAccumulateAndOnlyOneCompetingRevisionWins() = runBlocking {
        val source = store.source()
        val candidate = batch(source)
        assertTrue(store.replaceWindows(candidate,source.generation,source.revision) is UsageCommitResult.Applied)
        assertEquals(UsageCommitResult.Stale,store.replaceWindows(candidate,source.generation,source.revision))
        val current = store.source()
        assertTrue(store.replaceWindows(candidate,current.generation,current.revision) is UsageCommitResult.Applied)
        assertEquals(1,db.usageDao().windowCount("phone"))
        assertEquals(1,db.usageDao().intervalCount("phone"))
        assertEquals(60L,store.readDay(request(100))!!.observedForegroundMs)
        assertEquals(100L,store.source().processedThroughMs)
        assertNotNull(store.source().frontierJson)
    }

    @Test fun aBackwardCursorCannotReplaceTheFrontierAtTheCommittedCursor() = runBlocking {
        var source = store.source()
        store.replaceWindows(batch(source),source.generation,source.revision)
        source = store.source()
        val backward = UsageWindowBatch(source.deviceId,source.collectionEpochId,emptyList(),50,
            UsageStoredFrontier(ReplayFrontier(known=true),50,1,100,100,source.collectionEpochId,source.generation))
        var rejected = false
        try { store.replaceWindows(backward,source.generation,source.revision) } catch (_: IllegalArgumentException) { rejected = true }
        assertTrue(rejected)
        assertEquals(source,store.source())
    }

    private fun event(at: Long,type: UsageEventType,activity: String? = "Main") =
        UsageEvent(at,if(type==UsageEventType.STARTUP) null else "app",activity,type)
    private fun eventsBatch(source: UsageSourceRecord,range: UsageRange,events: List<UsageEvent>,seed: ReplayFrontier = ReplayFrontier()): UsageWindowBatch {
        now=ClockReading(range.endMs,range.endMs,1)
        val replay=replayUsage(events,range,seed)
        return UsageWindowBatch(source.deviceId,source.collectionEpochId,
            listOf(UsageWindowCapture(Math.floorDiv(range.startMs,USAGE_HOUR_MS)*USAGE_HOUR_MS,range,range.endMs,listOf(range),replay)),
            range.endMs,UsageStoredFrontier(replay.frontier,range.endMs,1,range.endMs,range.endMs,source.collectionEpochId,source.generation))
    }
    private fun overlappingHead(source: UsageSourceRecord) = eventsBatch(source,UsageRange(10,USAGE_HOUR_MS),
        listOf(event(10,UsageEventType.STARTUP),event(20,UsageEventType.RESUME,"Closed"),
            event(30,UsageEventType.RESUME,"Open"),event(80,UsageEventType.PAUSE,"Closed")))

    @Test fun aCursorCannotAdvanceAcrossUncommittedMissingWindows() = runBlocking {
        var source=store.source();store.replaceWindows(batch(source),source.generation,source.revision);source=store.source()
        val missing=UsageWindowBatch(source.deviceId,source.collectionEpochId,emptyList(),200,
            UsageStoredFrontier(ReplayFrontier(),200,1,200,200,source.collectionEpochId,source.generation))
        var rejected=false
        try { store.replaceWindows(missing,source.generation,source.revision) } catch (_: IllegalArgumentException) { rejected=true }
        assertTrue(rejected);assertEquals(source,store.source())
    }

    @Test fun explicitGapKeepsItsReasonAndDoesNotInventASuccessfulReadTime() = runBlocking {
        val source=store.source();val range=UsageRange(10,100)
        val window=UsageWindowCapture(0,range,100,emptyList(),ReplayResult(emptyList(),emptyList(),false),
            unreadRanges=listOf(CoverageGap(range,CoverageReason.STORAGE_LOCKED)))
        val candidate=UsageWindowBatch(source.deviceId,source.collectionEpochId,listOf(window),100,
            UsageStoredFrontier(ReplayFrontier(),100,1,100,100,source.collectionEpochId,source.generation))
        store.replaceWindows(candidate,source.generation,source.revision)
        val day=store.readDay(request(100))!!
        assertTrue(day.coverage.readRanges.isEmpty());assertTrue(day.apps.isEmpty())
        assertTrue(day.coverage.unreadRanges.any { it.range==range && it.reason==CoverageReason.STORAGE_LOCKED })
        assertNull(day.coverage.lastSuccessfulReadAtMs);assertNull(store.source().lastSuccessfulReadAtMs)
    }

    @Test fun closingAnEpisodeFinalizesItsEarlierHourWithoutLeavingGuessedPrefixes() = runBlocking {
        var source=store.source();val head=overlappingHead(source)
        store.replaceWindows(head,source.generation,source.revision);source=store.source()
        val openId=head.windows.single().replay.intervals.single { it.provisional }.episodeId
        val tail=eventsBatch(source,UsageRange(USAGE_HOUR_MS,USAGE_HOUR_MS+200),
            listOf(event(USAGE_HOUR_MS+150,UsageEventType.PAUSE,"Open")),head.frontier!!.state)
        store.replaceWindows(tail,source.generation,source.revision)
        assertFalse(db.usageDao().windowIntervals("phone",source.collectionEpochId,0).single { it.episodeId==openId }.provisional)
        val day=store.readDay(request(USAGE_HOUR_MS+200))!!
        assertEquals(USAGE_HOUR_MS+130,day.observedForegroundMs)
        assertFalse(day.coverage.uncertainRanges.any { it.reason==CoverageReason.OPEN_INTERVAL && it.episodeId==openId })
    }

    @Test fun oneBatchClosingInALaterHourFinalizesItsOwnEarlierPrefix() = runBlocking {
        val source=store.source();val head=overlappingHead(source)
        val tail=eventsBatch(source,UsageRange(USAGE_HOUR_MS,USAGE_HOUR_MS+200),
            listOf(event(USAGE_HOUR_MS+150,UsageEventType.PAUSE,"Open")),head.frontier!!.state)
        val together=tail.copy(windows=head.windows+tail.windows)
        store.replaceWindows(together,source.generation,source.revision)
        assertFalse(db.usageDao().windowIntervals("phone",source.collectionEpochId,0).any { it.provisional })
        assertFalse(store.readDay(request(USAGE_HOUR_MS+200))!!.coverage.uncertainRanges.any { it.reason==CoverageReason.OPEN_INTERVAL })
    }

    @Test fun closingExactlyAtHourBoundaryFinalizesThePreviousHour() = runBlocking {
        var source=store.source();val head=overlappingHead(source)
        store.replaceWindows(head,source.generation,source.revision);source=store.source()
        val tail=eventsBatch(source,UsageRange(USAGE_HOUR_MS,USAGE_HOUR_MS+200),
            listOf(event(USAGE_HOUR_MS,UsageEventType.PAUSE,"Open")),head.frontier!!.state)
        assertTrue(tail.windows.single().replay.intervals.isEmpty())
        store.replaceWindows(tail,source.generation,source.revision)
        assertFalse(db.usageDao().windowIntervals("phone",source.collectionEpochId,0).any { it.provisional })
        val beforeReboot=store.readDay(request(USAGE_HOUR_MS+200))!!.observedForegroundMs
        source=store.source();now=ClockReading(USAGE_HOUR_MS+300,100,2)
        store.replaceWindows(UsageWindowBatch(source.deviceId,source.collectionEpochId,emptyList(),USAGE_HOUR_MS+200,
            UsageStoredFrontier(ReplayFrontier(),USAGE_HOUR_MS+200,2,now.wallMs,now.elapsedMs,source.collectionEpochId,source.generation),
            invalidateProvisional=true),source.generation,source.revision)
        assertEquals(beforeReboot,store.readDay(request(now.wallMs))!!.observedForegroundMs)
    }

    @Test fun oneBatchRebootCannotPersistItsOwnEarlierOfflineGuesses() = runBlocking {
        val source=store.source();val head=overlappingHead(source)
        val tail=eventsBatch(source,UsageRange(USAGE_HOUR_MS,USAGE_HOUR_MS+200),
            listOf(event(USAGE_HOUR_MS+100,UsageEventType.STARTUP)),head.frontier!!.state)
        val together=tail.copy(windows=head.windows+tail.windows,
            frontier=tail.frontier!!.copy(bootCount=2,elapsedMs=200))
        store.replaceWindows(together,source.generation,source.revision)
        val day=store.readDay(request(USAGE_HOUR_MS+200))!!
        assertEquals(60L,day.observedForegroundMs)
        assertFalse(db.usageDao().windowIntervals("phone",source.collectionEpochId,0).any { it.provisional })
        assertFalse(day.coverage.uncertainRanges.any { it.reason==CoverageReason.OPEN_INTERVAL })
        assertTrue(day.coverage.uncertainRanges.any { it.reason==CoverageReason.REBOOT_UNKNOWN })
    }

    @Test fun rebootDropsGuessedTailsButPreservesOverlappingClosedEvidence() = runBlocking {
        var source=store.source();store.replaceWindows(overlappingHead(source),source.generation,source.revision);source=store.source()
        now=ClockReading(USAGE_HOUR_MS+100,100,2)
        val reset=UsageWindowBatch(source.deviceId,source.collectionEpochId,emptyList(),USAGE_HOUR_MS,
            UsageStoredFrontier(ReplayFrontier(),USAGE_HOUR_MS,2,now.wallMs,now.elapsedMs,source.collectionEpochId,source.generation),
            invalidateProvisional=true)
        store.replaceWindows(reset,source.generation,source.revision)
        val day=store.readDay(request(now.wallMs))!!
        assertEquals(60L,day.observedForegroundMs);assertEquals(1,db.usageDao().intervalCount("phone"))
        assertTrue(day.coverage.uncertainRanges.any { it.reason==CoverageReason.REBOOT_UNKNOWN })
        assertFalse(day.coverage.uncertainRanges.any { it.reason==CoverageReason.OPEN_INTERVAL })
    }

    @Test fun incompleteRequeryRetainsClosedEvidenceStaleWhileAttemptCursorProgresses() = runBlocking {
        var source=store.source();store.replaceWindows(batch(source),source.generation,source.revision);source=store.source()
        val empty=eventsBatch(source,UsageRange(10,200),emptyList())
        val result=store.replaceWindows(empty,source.generation,source.revision)
        assertTrue(result is UsageCommitResult.Applied && result.qualified)
        val day=store.readDay(request(200))!!
        assertEquals(60L,day.observedForegroundMs);assertEquals(100L,day.coverage.lastSuccessfulReadAtMs)
        assertTrue(day.coverage.unreadRanges.any { it.reason==CoverageReason.SOURCE_REQUERY_INCOMPLETE })
        assertEquals(200L,store.source().processedThroughMs);assertNull(store.source().frontierJson)
    }

    @Test fun deletionRejectsLateWorkAndReenableCannotResurrectOldHistory() = runBlocking {
        val source = store.source(); val pending = batch(source)
        store.replaceWindows(pending,source.generation,source.revision)
        store.clearUsage(150)
        val cleared = store.source()
        assertFalse(cleared.enabled);assertEquals(150L,cleared.readFloorMs)
        assertEquals(UsageCommitResult.Stale,store.replaceWindows(pending,source.generation,source.revision))
        assertEquals(0,db.usageDao().windowCount("phone"));assertNull(store.readDay(request(150)))
        val enabled = store.setCollectionEnabled(true,200)
        assertTrue(enabled.enabled);assertEquals(200L,enabled.consentStartMs)
        assertNotEquals(source.collectionEpochId,enabled.collectionEpochId)
        assertEquals(UsageCommitResult.Stale,store.replaceWindows(pending,enabled.generation,enabled.revision))
        assertNull(store.readDay(request(210)))
    }

    @Test fun newClosedEvidenceInAnIncompleteRereadHasMatchingReadCoverage()=runBlocking {
        var source=store.source();store.replaceWindows(batch(source),source.generation,source.revision);source=store.source()
        val next=eventsBatch(source,UsageRange(10,200),listOf(event(150,UsageEventType.RESUME,"New"),event(180,UsageEventType.PAUSE,"New")))
        assertTrue((store.replaceWindows(next,source.generation,source.revision) as UsageCommitResult.Applied).qualified)
        val day=store.readDay(request(200))!!
        assertEquals(90L,day.observedForegroundMs)
        for(item in db.usageDao().intervals("phone",0,200)) {
            assertEquals(item.endMs-item.startMs,unionDuration(day.coverage.readRanges,UsageRange(item.startMs,item.endMs)))
        }
        assertTrue(day.coverage.unreadRanges.none { intersectUsage(it.range,UsageRange(150,180))!=null })
        assertEquals(source.generation+1,store.source().generation)
    }

    @Test fun deletionAfterABackwardClockKeepsTheCommittedReadFloor()=runBlocking {
        val source=store.source();store.replaceWindows(batch(source),source.generation,source.revision)
        store.clearUsage(50)
        assertEquals(100L,store.source().readFloorMs)
        assertFalse(store.source().enabled)
    }

    @Test fun stopAndReenablePreserveDisjointConsentEpochsInsideOneUtcHour() = runBlocking {
        var source = store.source()
        store.replaceWindows(batch(source),source.generation,source.revision)
        store.setCollectionEnabled(false,100)
        assertEquals(60L,store.readDay(request(150))!!.observedForegroundMs)
        source = store.setCollectionEnabled(true,200)
        store.replaceWindows(batch(source,200,300),source.generation,source.revision)
        val day = store.readDay(request(300))!!
        assertEquals(2,db.usageDao().windowCount("phone"))
        assertEquals(130L,day.observedForegroundMs)
        assertTrue(day.coverage.unreadRanges.any { it.range == UsageRange(100,200) && it.reason == CoverageReason.COLLECTION_STOPPED })
    }

    @Test fun failedIntervalInsertRollsBackWindowCursorAndFrontierTogether() = runBlocking {
        val source = store.source()
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_usage_fixture BEFORE INSERT ON usage_intervals WHEN NEW.packageName='abort' BEGIN SELECT RAISE(ABORT, 'fixture failure'); END")
        var failed = false
        try { store.replaceWindows(batch(source,name="abort"),source.generation,source.revision) } catch (_: android.database.sqlite.SQLiteException) { failed = true }
        assertTrue(failed)
        assertEquals(0,db.usageDao().windowCount("phone"));assertEquals(0,db.usageDao().intervalCount("phone"))
        assertEquals(source,store.source())
    }

    @Test fun coreRestorePreservesUsageButInvalidatesPreRestoreCollectorStamp() = runBlocking {
        db.dao().saveTask(TaskRecord("habit","Read a page",createdAt=1))
        db.dao().complete(CompletionRecord("habit","2026-11-14","UTC","Keep this note"))
        val snapshot = db.dao().snapshot()
        var source = store.source();val candidate = batch(source)
        store.replaceWindows(candidate,source.generation,source.revision)
        assertEquals(BackupCodec.encode(snapshot),BackupCodec.encode(db.dao().snapshot()))
        source = store.source()
        db.dao().restore(snapshot)
        val after = store.source()
        assertTrue(after.generation > source.generation)
        assertEquals(source.collectionEpochId,after.collectionEpochId)
        assertEquals(source.enabled,after.enabled);assertEquals(source.readFloorMs,after.readFloorMs)
        assertEquals(60L,store.readDay(request(100))!!.observedForegroundMs)
        assertEquals(UsageCommitResult.Stale,store.replaceWindows(candidate,source.generation,source.revision))
        assertEquals(snapshot,db.dao().snapshot())
        store.clearUsage(150)
        assertEquals(snapshot,db.dao().snapshot())
    }
}
