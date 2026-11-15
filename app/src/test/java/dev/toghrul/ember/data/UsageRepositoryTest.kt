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
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class UsageRepositoryTest {
    private val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),EmberDatabase::class.java).build()
    private var now=1000L
    private val clock={ClockReading(now,now,1)}
    private val store=UsageStore(db,"phone",clock)
    private val reader=Reader()
    private class Reader:UsageReader {
        var permission=UsageAccess.GRANTED
        var answer:UsageReadResult=UsageReadResult.Events(listOf(UsageEvent(2000,"a","Main",UsageEventType.RESUME),UsageEvent(3000,"a","Main",UsageEventType.PAUSE)),4000)
        var block:suspend (UsageReadRequest)->Unit={}
        override fun access()=permission
        override suspend fun read(request:UsageReadRequest):UsageReadResult {
            block(request)
            val value=answer
            return if(value is UsageReadResult.Events) value.copy(checkedAtMs=request.range.endMs,
                events=value.events.filter { it.timestampMs>=request.range.startMs && it.timestampMs<request.range.endMs }) else value
        }
        override fun label(packageName:String):String?=null
    }
    private suspend fun repo(legacy:UsageSettings=UsageSettings("phone")):UsageRepository {
        store.ensureLocal(legacy)
        return UsageRepository.create(reader,store,clock)
    }
    private fun request(id:String="r",end:Long=now,device:String="phone")=UsageRequest(id,device,LocalDate.parse("1970-01-01"),"UTC",end)
    @After fun close(){db.close()}

    @Test fun initiallyOffDoesNotReadOrDemandAccess()=runBlocking {
        reader.block={error("Off collection read the platform")};val repo=repo();now=4000
        repo.refresh(request())
        assertEquals(UsageAccess.OFF,repo.state.value.access);assertEquals(UsagePhase.UNAVAILABLE,repo.state.value.phase);assertNull(repo.state.value.payload)
    }
    @Test fun repeatedReadsReplaceSnapshotAndNeverCountPreConsentActivity()=runBlocking {
        val repo=repo();repo.setCollectionEnabled(true);now=4000;repeat(2){repo.refresh(request())}
        val data=repo.state.value.payload!!
        assertEquals(1000L,data.observedForegroundMs);assertEquals(1000L,data.apps.single().observedForegroundMs)
        assertEquals(UsagePhase.PARTIAL,repo.state.value.phase)
        assertTrue(data.coverage.unreadRanges.any {it.reason==CoverageReason.BEFORE_ENABLED});assertEquals("a",data.apps.single().packageName)
    }
    @Test fun emptySuccessfulQueryRemainsPartialInsteadOfZeroClaim()=runBlocking {
        reader.answer=UsageReadResult.Events(emptyList(),4000);val repo=repo();repo.setCollectionEnabled(true);now=4000;repo.refresh(request())
        assertEquals(UsagePhase.PARTIAL,repo.state.value.phase)
        assertTrue(repo.state.value.payload!!.coverage.uncertainRanges.any {it.reason==CoverageReason.SEED_UNKNOWN})
    }
    @Test fun failedRefreshRetainsAcceptedDurationAndCompletesEveryTime()=runBlocking {
        val repo=repo();repo.setCollectionEnabled(true);now=4000;repo.refresh(request());now=5000
        reader.answer=UsageReadResult.Failed(UsageProblemCode.QUERY_FAILED)
        repeat(2){repo.refresh(request("again$it"));assertEquals(1000L,repo.state.value.payload!!.observedForegroundMs)
            assertEquals(UsageRefresh.FAILED,repo.state.value.refresh);assertEquals(UsageProblemCode.QUERY_FAILED,repo.state.value.problem!!.code)}
    }
    @Test fun disableDuringReadRejectsItsLateCompletionAndReenableStartsNewEpoch()=runBlocking {
        val repo=repo();repo.setCollectionEnabled(true);val oldEpoch=store.source().collectionEpochId
        val entered=CompletableDeferred<Unit>();val gate=CompletableDeferred<Unit>();reader.block={entered.complete(Unit);gate.await()};now=4000
        val pending=async{repo.refresh(request())};entered.await();now=5000;repo.setCollectionEnabled(false);gate.complete(Unit);pending.await()
        assertEquals(UsageAccess.OFF,repo.state.value.access);assertNull(repo.state.value.payload)
        now=6000;repo.setCollectionEnabled(true);assertNotEquals(oldEpoch,store.source().collectionEpochId);assertEquals(6000L,store.source().consentStartMs)
    }
    @Test fun changingRequestWhileReadIsBlockedNeverPublishesOldDevice()=runBlocking {
        val repo=repo();repo.setCollectionEnabled(true)
        val entered=CompletableDeferred<Unit>();val gate=CompletableDeferred<Unit>();reader.block={entered.complete(Unit);gate.await()};now=4000
        val pending=async{repo.refresh(request("old"))};entered.await();repo.refresh(request("foreign",device="other-device"));gate.complete(Unit);pending.await()
        assertEquals("other-device",repo.state.value.request.deviceId);assertNull(repo.state.value.payload);assertEquals(UsageAccess.UNSUPPORTED,repo.state.value.access)
    }
    @Test fun revocationRetainsHistoryAsStoppedAndNeverQueriesAgain()=runBlocking {
        val repo=repo();repo.setCollectionEnabled(true);now=4000;repo.refresh(request())
        reader.permission=UsageAccess.NEEDS_ACCESS;reader.block={error("Denied access read the platform")};now=6000;repo.refresh(request("revoked"))
        assertEquals(UsageAccess.NEEDS_ACCESS,repo.state.value.access);assertEquals(1000L,repo.state.value.payload!!.observedForegroundMs);assertEquals(UsagePhase.PARTIAL,repo.state.value.phase)
    }
    @Test fun clearDuringReadLeavesCollectionOffAndDoesNotResurrectData()=runBlocking {
        val repo=repo();repo.setCollectionEnabled(true)
        val entered=CompletableDeferred<Unit>();val gate=CompletableDeferred<Unit>();reader.block={entered.complete(Unit);gate.await()};now=4000
        val pending=async{repo.refresh(request())};entered.await();now=5000;repo.clearUsage();gate.complete(Unit);pending.await()
        assertFalse(store.source().enabled);assertEquals(5000L,store.source().readFloorMs);assertNull(repo.state.value.payload)
    }
    @Test fun stopAndReenableKeepPriorEpochWithoutBridgingUnreadTime()=runBlocking {
        val repo=repo();repo.setCollectionEnabled(true);now=4000;repo.refresh(request())
        now=5000;repo.setCollectionEnabled(false);now=6000;repo.setCollectionEnabled(true)
        reader.answer=UsageReadResult.Events(listOf(UsageEvent(7000,"b","Main",UsageEventType.RESUME),UsageEvent(8000,"b","Main",UsageEventType.PAUSE)),9000)
        now=9000;repo.refresh(request("new-epoch"))
        assertEquals(2000L,repo.state.value.payload!!.observedForegroundMs);assertEquals(2,repo.state.value.payload!!.apps.size)
        assertTrue(repo.state.value.payload!!.coverage.unreadRanges.any{it.range==UsageRange(4000,6000)})
    }
    @Test fun userStorageLockBeforeCommitCannotPublishANewReading()=runBlocking {
        val repo=repo();repo.setCollectionEnabled(true);reader.block={reader.permission=UsageAccess.USER_STORAGE_LOCKED};now=4000;repo.refresh(request())
        assertEquals(UsageAccess.USER_STORAGE_LOCKED,repo.state.value.access);assertNull(repo.state.value.payload)
    }
    @Test fun reopenedRepositoryReadsEnabledHistoryBeforeItsProcessStarted()=runBlocking {
        reader.answer=UsageReadResult.Events(listOf(UsageEvent(5000,"old","Main",UsageEventType.RESUME),UsageEvent(6000,"old","Main",UsageEventType.PAUSE),UsageEvent(11000,"new","Main",UsageEventType.RESUME),UsageEvent(12000,"new","Main",UsageEventType.PAUSE)),14000)
        now=14000;val first=repo(UsageSettings("phone",enabled=true,consentStartMs=1000,collectionEpochId="old"));first.refresh(request())
        val reopened=repo(UsageSettings("phone"));reopened.select(request("reopen"))
        assertEquals(2000L,reopened.state.value.payload!!.observedForegroundMs);assertEquals(setOf("old","new"),reopened.state.value.payload!!.apps.map{it.packageName}.toSet())
    }
    @Test fun firstSettingsGrantKeepsExplicitEnableTimeButRegrantDoesNotBackfill()=runBlocking {
        reader.permission=UsageAccess.NEEDS_ACCESS;val repo=repo();repo.setCollectionEnabled(true);now=2000;repo.refresh(request())
        now=4000;reader.permission=UsageAccess.GRANTED;repo.refresh(request())
        assertEquals(1000L,store.source().consentStartMs);assertEquals(1000L,repo.state.value.payload!!.observedForegroundMs)
        now=5000;reader.permission=UsageAccess.NEEDS_ACCESS;repo.refresh(request("lost"))
        now=6000;reader.permission=UsageAccess.GRANTED;repo.refresh(request("back"))
        assertEquals(6000L,store.source().consentStartMs);assertEquals(1000L,repo.state.value.payload!!.observedForegroundMs)
    }
    @Test fun unsupportedAccessBeforeCommitRetainsHistoryWithoutClaimingGrant()=runBlocking {
        val repo=repo();repo.setCollectionEnabled(true);now=4000;repo.refresh(request())
        reader.block={reader.permission=UsageAccess.UNSUPPORTED};now=5000;repo.refresh(request("unsupported"))
        assertEquals(UsageAccess.UNSUPPORTED,repo.state.value.access);assertEquals(UsagePhase.PARTIAL,repo.state.value.phase)
        assertEquals(1000L,repo.state.value.payload!!.observedForegroundMs);assertEquals(UsageProblemCode.UNSUPPORTED,repo.state.value.problem!!.code)
    }
}
