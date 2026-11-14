package dev.toghrul.ember.data

import dev.toghrul.ember.domain.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class UsageRepositoryTest {
    private class Prefs : UsagePreferences {
        var saved=UsageSettings("phone")
        override fun read()=saved
        override fun write(value:UsageSettings) { saved=value }
    }
    private class Reader : UsageReader {
        var permission=UsageAccess.GRANTED
        var answer:UsageReadResult=UsageReadResult.Events(listOf(UsageEvent(2000,"a","Main",UsageEventType.RESUME),UsageEvent(3000,"a","Main",UsageEventType.PAUSE)),4000)
        var block:suspend (UsageReadRequest)->UsageReadResult = { answer }
        override fun access()=permission
        override suspend fun read(request:UsageReadRequest)=block(request)
        override fun label(packageName:String):String?=null
    }
    private fun request(id:String="r", end:Long=4000, day:String="1970-01-01",device:String="phone") = UsageRequest(id,device,LocalDate.parse(day),"UTC",end)

    @Test fun initiallyOffDoesNotReadOrDemandAccess()=runTest {
        val prefs=Prefs();val reader=Reader();reader.block={ error("Off collection read the platform") }
        val repo=UsageRepository(reader,prefs){ClockReading(1000,1000,1)}
        repo.refresh(request())
        assertEquals(UsageAccess.OFF,repo.state.value.access)
        assertEquals(UsagePhase.UNAVAILABLE,repo.state.value.phase)
        assertNull(repo.state.value.payload)
    }
    @Test fun repeatedReadsReplaceSnapshotAndNeverCountPreConsentActivity()=runTest {
        val prefs=Prefs();val reader=Reader();val repo=UsageRepository(reader,prefs){ClockReading(1000,1000,1)}
        repo.setCollectionEnabled(true)
        repeat(2){repo.refresh(request())}
        assertEquals(1000L,repo.state.value.payload!!.observedForegroundMs)
        assertEquals(1000L,repo.state.value.payload!!.apps.single().observedForegroundMs)
        assertEquals(UsagePhase.PARTIAL,repo.state.value.phase)
        assertTrue(repo.state.value.payload!!.coverage.unreadRanges.any { it.reason==CoverageReason.BEFORE_ENABLED })
        assertEquals("a",repo.state.value.payload!!.apps.single().packageName)
    }
    @Test fun emptySuccessfulQueryRemainsPartialInsteadOfZeroClaim()=runTest {
        val reader=Reader();reader.answer=UsageReadResult.Events(emptyList(),4000)
        val repo=UsageRepository(reader,Prefs()){ClockReading(1000,1000,1)}
        repo.setCollectionEnabled(true);repo.refresh(request())
        assertEquals(UsagePhase.PARTIAL,repo.state.value.phase)
        assertTrue(repo.state.value.payload!!.coverage.uncertainRanges.any { it.reason==CoverageReason.SEED_UNKNOWN })
    }
    @Test fun failedRefreshRetainsAcceptedDurationAndCompletesEveryTime()=runTest {
        val reader=Reader();val repo=UsageRepository(reader,Prefs()){ClockReading(1000,1000,1)}
        repo.setCollectionEnabled(true);repo.refresh(request())
        reader.answer=UsageReadResult.Failed(UsageProblemCode.QUERY_FAILED)
        repeat(2){repo.refresh(request("again$it",5000))
            assertEquals(1000L,repo.state.value.payload!!.observedForegroundMs)
            assertEquals(UsageRefresh.FAILED,repo.state.value.refresh)
            assertEquals(UsageProblemCode.QUERY_FAILED,repo.state.value.problem!!.code)
        }
    }
    @Test fun disableDuringReadRejectsItsLateCompletionAndReenableStartsNewEpoch()=runTest {
        var now=1000L;val prefs=Prefs();val reader=Reader();val gate=CompletableDeferred<UsageReadResult>()
        val repo=UsageRepository(reader,prefs){ClockReading(now,now,1)}
        repo.setCollectionEnabled(true);val oldEpoch=prefs.saved.collectionEpochId
        reader.block={gate.await()}
        val pending=launch{repo.refresh(request())};runCurrent()
        now=5000;repo.setCollectionEnabled(false)
        gate.complete(reader.answer);pending.join()
        assertEquals(UsageAccess.OFF,repo.state.value.access);assertNull(repo.state.value.payload)
        now=6000;repo.setCollectionEnabled(true)
        assertNotEquals(oldEpoch,prefs.saved.collectionEpochId)
        assertEquals(6000L,prefs.saved.consentStartMs)
    }
    @Test fun changingRequestWhileReadIsBlockedNeverPublishesOldDevice()=runTest {
        val reader=Reader();val gate=CompletableDeferred<UsageReadResult>()
        val repo=UsageRepository(reader,Prefs()){ClockReading(1000,1000,1)}
        repo.setCollectionEnabled(true);reader.block={gate.await()}
        val pending=launch{repo.refresh(request("old"))};runCurrent()
        repo.refresh(request("foreign",device="other-device"))
        gate.complete(reader.answer);pending.join()
        assertEquals("other-device",repo.state.value.request.deviceId)
        assertNull(repo.state.value.payload)
        assertEquals(UsageAccess.UNSUPPORTED,repo.state.value.access)
    }
    @Test fun revocationRetainsHistoryAsStoppedAndNeverQueriesAgain()=runTest {
        val reader=Reader();val repo=UsageRepository(reader,Prefs()){ClockReading(1000,1000,1)}
        repo.setCollectionEnabled(true);repo.refresh(request())
        reader.permission=UsageAccess.NEEDS_ACCESS;reader.block={error("Denied access read the platform")}
        repo.refresh(request("revoked",6000))
        assertEquals(UsageAccess.NEEDS_ACCESS,repo.state.value.access)
        assertEquals(1000L,repo.state.value.payload!!.observedForegroundMs)
        assertEquals(UsagePhase.PARTIAL,repo.state.value.phase)
    }
    @Test fun clearDuringReadLeavesCollectionOffAndDoesNotResurrectData()=runTest {
        var now=1000L;val prefs=Prefs();val reader=Reader();val gate=CompletableDeferred<UsageReadResult>()
        val repo=UsageRepository(reader,prefs){ClockReading(now,now,1)}
        repo.setCollectionEnabled(true);reader.block={gate.await()}
        val pending=launch{repo.refresh(request())};runCurrent()
        now=5000;repo.clearUsage();gate.complete(reader.answer);pending.join()
        assertFalse(prefs.saved.enabled);assertEquals(5000L,prefs.saved.readFloorMs)
        assertNull(repo.state.value.payload)
    }
    @Test fun stopAndReenableKeepPriorEpochWithoutBridgingUnreadTime()=runTest {
        var now=1000L;val reader=Reader();val repo=UsageRepository(reader,Prefs()){ClockReading(now,now,1)}
        repo.setCollectionEnabled(true);repo.refresh(request())
        now=5000;repo.setCollectionEnabled(false);now=6000;repo.setCollectionEnabled(true)
        reader.answer=UsageReadResult.Events(listOf(UsageEvent(7000,"b","Main",UsageEventType.RESUME),UsageEvent(8000,"b","Main",UsageEventType.PAUSE)),9000)
        repo.refresh(request("new-epoch",9000))
        assertEquals(2000L,repo.state.value.payload!!.observedForegroundMs)
        assertEquals(2,repo.state.value.payload!!.apps.size)
        assertTrue(repo.state.value.payload!!.coverage.unreadRanges.any{it.range==UsageRange(4000,6000)})
    }
    @Test fun userStorageLockBeforeCommitCannotPublishANewReading()=runTest {
        val reader=Reader();val repo=UsageRepository(reader,Prefs()){ClockReading(1000,1000,1)}
        repo.setCollectionEnabled(true)
        reader.block={reader.permission=UsageAccess.USER_STORAGE_LOCKED;reader.answer}
        repo.refresh(request())
        assertEquals(UsageAccess.USER_STORAGE_LOCKED,repo.state.value.access)
        assertNull(repo.state.value.payload)
    }
    @Test fun reopenedEmberDoesNotBackfillBeforeItsTemporaryReadingPeriod()=runTest {
        val prefs=Prefs();prefs.saved=UsageSettings("phone",enabled=true,consentStartMs=1000,collectionEpochId="old")
        val reader=Reader();reader.answer=UsageReadResult.Events(listOf(UsageEvent(5000,"old","Main",UsageEventType.RESUME),UsageEvent(6000,"old","Main",UsageEventType.PAUSE),UsageEvent(11000,"new","Main",UsageEventType.RESUME),UsageEvent(12000,"new","Main",UsageEventType.PAUSE)),14000)
        val repo=UsageRepository(reader,prefs){ClockReading(10000,10000,1)};repo.refresh(request(end=14000))
        assertEquals(1000L,repo.state.value.payload!!.observedForegroundMs)
        assertEquals("new",repo.state.value.payload!!.apps.single().packageName)
    }

    @Test fun firstSettingsGrantKeepsExplicitEnableTimeButRegrantDoesNotBackfill()=runTest {
        var now=1000L;val prefs=Prefs();val reader=Reader();reader.permission=UsageAccess.NEEDS_ACCESS
        val repo=UsageRepository(reader,prefs){ClockReading(now,now,1)}
        repo.setCollectionEnabled(true);repo.refresh(request(end=2000))
        now=4000;reader.permission=UsageAccess.GRANTED;repo.refresh(request())
        assertEquals(1000L,prefs.saved.consentStartMs)
        assertEquals(1000L,repo.state.value.payload!!.observedForegroundMs)
        now=5000;reader.permission=UsageAccess.NEEDS_ACCESS;repo.refresh(request("lost",5000))
        now=6000;reader.permission=UsageAccess.GRANTED;repo.refresh(request("back",7000))
        assertEquals(6000L,prefs.saved.consentStartMs)
        assertEquals(1000L,repo.state.value.payload!!.observedForegroundMs)
    }

    @Test fun unsupportedAccessBeforeCommitRetainsHistoryWithoutClaimingGrant()=runTest {
        val reader=Reader();val repo=UsageRepository(reader,Prefs()){ClockReading(1000,1000,1)}
        repo.setCollectionEnabled(true);repo.refresh(request())
        val previous=repo.state.value.payload!!.observedForegroundMs
        reader.block={reader.permission=UsageAccess.UNSUPPORTED;reader.answer}
        repo.refresh(request("unsupported",5000))
        assertEquals(UsageAccess.UNSUPPORTED,repo.state.value.access)
        assertEquals(UsagePhase.PARTIAL,repo.state.value.phase)
        assertEquals(previous,repo.state.value.payload!!.observedForegroundMs)
        assertEquals(UsageProblemCode.UNSUPPORTED,repo.state.value.problem!!.code)
    }

}
