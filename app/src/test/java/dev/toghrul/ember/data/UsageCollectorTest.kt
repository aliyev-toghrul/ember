package dev.toghrul.ember.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class UsageCollectorTest {
    private val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),EmberDatabase::class.java).build()
    private var now=1000L
    private var boot=1
    private var elapsed=1000L
    private val clock={ClockReading(now,elapsed,boot)}
    private val store=UsageStore(db,"phone",clock)
    private val reader=Reader()
    private class Reader:UsageReader {
        var permission=UsageAccess.GRANTED
        var events=emptyList<UsageEvent>()
        val requests=mutableListOf<UsageReadRequest>()
        var block:suspend (UsageReadRequest)->Unit={}
        override fun access()=permission
        override suspend fun read(request:UsageReadRequest):UsageReadResult {
            requests+=request;block(request)
            return UsageReadResult.Events(events.filter { it.timestampMs>=request.range.startMs && it.timestampMs<request.range.endMs },request.range.endMs)
        }
        override fun label(packageName:String):String?=null
    }
    private suspend fun enabled():UsageCollector {
        store.ensureLocal(UsageSettings("phone"));store.setCollectionEnabled(true,now)
        return UsageCollector(reader,store,clock)
    }
    private fun at(value:Long) {now=value;elapsed=value}
    private fun request()=UsageRequest("day","phone",Instant.ofEpochMilli(now).atZone(java.time.ZoneOffset.UTC).toLocalDate(),"UTC",now)
    @After fun close(){db.close()}

    @Test fun repeatedHourlyReadsFinalizeAnOriginalEpisodeAcrossStoredBoundaries()=runBlocking {
        val collector=enabled()
        reader.events=listOf(UsageEvent(2000,"app","Main",UsageEventType.RESUME))
        at(USAGE_HOUR_MS+1000);assertNull(collector.collect(now).problem)
        reader.events=reader.events+UsageEvent(2*USAGE_HOUR_MS,"app","Main",UsageEventType.PAUSE)
        at(2*USAGE_HOUR_MS+1000);assertNull(collector.collect(now).problem)
        assertEquals(2*USAGE_HOUR_MS-2000,store.readDay(request())!!.observedForegroundMs)
        assertTrue(db.usageDao().intervals("phone",0,now).none { it.provisional })
        val accepted=store.readDay(request())!!.observedForegroundMs
        collector.collect(now)
        assertEquals(accepted,store.readDay(request())!!.observedForegroundMs)
    }

    @Test fun longAbsenceReadsAtMost48HoursAndDoesNotCarryOpenActivityAcrossTheGap()=runBlocking {
        val collector=enabled();reader.events=listOf(UsageEvent(2000,"old","Main",UsageEventType.RESUME))
        at(4000);collector.collect(now)
        reader.events=emptyList();at(4*24*USAGE_HOUR_MS+USAGE_HOUR_MS);collector.collect(now)
        val latest=reader.requests.last().range
        assertTrue(latest.endMs-latest.startMs<=48*USAGE_HOUR_MS)
        assertTrue(latest.startMs>=now-48*USAGE_HOUR_MS)
        val day=store.readDay(request())!!
        assertEquals(0L,day.observedForegroundMs)
        assertTrue(day.coverage.uncertainRanges.any {it.reason==CoverageReason.SEED_UNKNOWN})
        assertEquals(now,store.source().processedThroughMs)
    }

    @Test fun permissionLostDuringReadCannotPersistItsResult()=runBlocking {
        val collector=enabled();reader.events=listOf(UsageEvent(2000,"a","Main",UsageEventType.RESUME))
        reader.block={reader.permission=UsageAccess.NEEDS_ACCESS};at(4000)
        assertEquals(UsageProblemCode.ACCESS_REQUIRED,collector.collect(now).problem?.code)
        assertEquals(0,db.usageDao().windowCount("phone"))
        assertTrue(store.source().awaitingAccess)
    }

    @Test fun deleteDuringReadRejectsTheCompletionInTheDatabaseTransaction()=runBlocking {
        val collector=enabled();val entered=CompletableDeferred<Unit>();val gate=CompletableDeferred<Unit>()
        reader.block={entered.complete(Unit);gate.await()};at(4000)
        val work=async {collector.collect(now)};entered.await();store.clearUsage(5000);gate.complete(Unit);work.await()
        assertFalse(store.source().enabled);assertEquals(5000L,store.source().readFloorMs)
        assertEquals(0,db.usageDao().windowCount("phone"))
    }

    @Test fun rebootDiscardsPreviouslyProvisionalTimeWithoutDeletingClosedEvidence()=runBlocking {
        val collector=enabled();reader.events=listOf(
            UsageEvent(1200,"closed","Main",UsageEventType.RESUME),UsageEvent(1800,"closed","Main",UsageEventType.PAUSE),
            UsageEvent(2000,"open","Main",UsageEventType.RESUME))
        at(4000);collector.collect(now)
        boot=2;at(5000);elapsed=2000;repeat(2){collector.collect(now)}
        assertEquals(600L,store.readDay(request())!!.observedForegroundMs)
        assertTrue(store.readDay(request())!!.coverage.reasons.contains(CoverageReason.REBOOT_UNKNOWN))
    }

    @Test fun backwardWallClockStillAcceptsClosedEvidenceAndNeverMovesTheCursorBack()=runBlocking {
        val collector=enabled();reader.events=listOf(UsageEvent(2000,"old","Main",UsageEventType.RESUME),
            UsageEvent(3000,"old","Main",UsageEventType.PAUSE))
        at(4*USAGE_HOUR_MS);collector.collect(now)
        val cursor=store.source().processedThroughMs
        now=2*USAGE_HOUR_MS;elapsed=4*USAGE_HOUR_MS+1000
        reader.events=reader.events+UsageEvent(USAGE_HOUR_MS+1000,"new","Main",UsageEventType.RESUME)+
            UsageEvent(USAGE_HOUR_MS+2000,"new","Main",UsageEventType.PAUSE)
        collector.collect(now)
        assertEquals(cursor,store.source().processedThroughMs)
        assertEquals(2000L,store.readDay(request())!!.observedForegroundMs)
        assertTrue(store.readDay(request())!!.coverage.reasons.contains(CoverageReason.CLOCK_DISCONTINUITY))
    }

    @Test fun incompleteRereadCannotLeaveATrustedDescendantSeed()=runBlocking {
        val collector=enabled();reader.events=listOf(UsageEvent(1000,null,null,UsageEventType.STARTUP),
            UsageEvent(2*USAGE_HOUR_MS+100,"a","Main",UsageEventType.RESUME),
            UsageEvent(2*USAGE_HOUR_MS+200,"a","Main",UsageEventType.PAUSE))
        at(3*USAGE_HOUR_MS+1000);collector.collect(now)
        reader.events=emptyList();at(4*USAGE_HOUR_MS+1000)
        assertEquals(UsageProblemCode.SOURCE_REQUERY_INCOMPLETE,collector.collect(now).problem?.code)
        at(5*USAGE_HOUR_MS+1000);collector.collect(now)
        assertTrue(store.readDay(request())!!.coverage.uncertainRanges.any {
            it.reason==CoverageReason.SEED_UNKNOWN && it.range.startMs>=3*USAGE_HOUR_MS
        })
    }

    @Test fun clockChangingDuringThePlatformReadRejectsThatSnapshot()=runBlocking {
        val collector=enabled();at(4000)
        reader.events=listOf(UsageEvent(2000,"a","Main",UsageEventType.RESUME))
        reader.block={now=5000;elapsed=9000}
        assertEquals(UsageProblemCode.QUERY_FAILED,collector.collect(now).problem?.code)
        assertEquals(0,db.usageDao().windowCount("phone"))
        assertEquals(CoverageReason.CLOCK_DISCONTINUITY.name,store.source().replayResetReason)
    }
}
