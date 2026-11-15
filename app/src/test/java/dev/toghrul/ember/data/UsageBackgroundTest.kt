package dev.toghrul.ember.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.*
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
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
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class UsageBackgroundTest {
    private val context=ApplicationProvider.getApplicationContext<Context>()
    private val db=Room.inMemoryDatabaseBuilder(context,EmberDatabase::class.java).build()
    private var now=1000L
    private val clock={ClockReading(now,now,1)}
    private val store=UsageStore(db,"phone",clock)
    private val reader=Reader()
    private val runtime=PhoneUsageRuntime(store,reader,clock)
    private class Reader:UsageReader {
        var permission=UsageAccess.GRANTED
        var reads=0
        var before:suspend ()->Unit={}
        override fun access()=permission
        override suspend fun read(request:UsageReadRequest):UsageReadResult {
            reads++;before()
            return UsageReadResult.Events(listOf(UsageEvent(2000,"app","Main",UsageEventType.RESUME),
                UsageEvent(3000,"app","Main",UsageEventType.PAUSE)),request.range.endMs)
        }
        override fun label(packageName:String):String?=null
    }
    @After fun close(){db.close()}
    private suspend fun enabled():UsageSourceRecord {
        store.ensureLocal(UsageSettings("phone"));return store.setCollectionEnabled(true,now)
    }
    private fun worker(source:UsageSourceRecord):UsageWorker = TestListenableWorkerBuilder<UsageWorker>(context,UsageWork.input(source))
        .setWorkerFactory(object:WorkerFactory(){
            override fun createWorker(appContext:Context,workerClassName:String,workerParameters:WorkerParameters):ListenableWorker =
                UsageWorker(appContext,workerParameters,{runtime},{})
        }).build()
    private fun request()=UsageRequest("day","phone",LocalDate.of(1970,1,1),"UTC",now)

    @Test fun currentWorkerCommitsRealHistoryAndAnObsoleteGenerationNeverReads()=runBlocking {
        val source=enabled();now=4000
        assertEquals(ListenableWorker.Result.success(),worker(source).doWork())
        assertEquals(1000L,store.readDay(request())!!.observedForegroundMs)
        val reads=reader.reads
        store.setCollectionEnabled(false,5000);store.setCollectionEnabled(true,6000);now=7000
        assertEquals(ListenableWorker.Result.success(),worker(source).doWork())
        assertEquals(reads,reader.reads)
    }
    @Test fun deletionWhileWorkerReadsCannotResurrectTheArchive()=runBlocking {
        val source=enabled();now=4000
        val entered=CompletableDeferred<Unit>();val gate=CompletableDeferred<Unit>()
        reader.before={entered.complete(Unit);gate.await()}
        val pending=async{worker(source).doWork()};entered.await();store.clearUsage(5000);gate.complete(Unit);pending.await()
        assertFalse(store.source().enabled);assertEquals(0,db.usageDao().windowCount("phone"))
    }
    @Test fun revokedAccessDoesNotQueryAndLockedStorageRemainsRetryable()=runBlocking {
        val source=enabled();now=4000
        reader.permission=UsageAccess.USER_STORAGE_LOCKED
        assertEquals(ListenableWorker.Result.retry(),worker(source).doWork());assertEquals(0,reader.reads)
        reader.permission=UsageAccess.NEEDS_ACCESS
        assertEquals(ListenableWorker.Result.success(),worker(source).doWork());assertEquals(0,reader.reads)
        assertEquals(0,db.usageDao().windowCount("phone"))
    }
    @Test fun schedulingIsUniqueAndStoppingOrRevokingCancelsIt()=runBlocking {
        val source=enabled()
        WorkManagerTestInitHelper.initializeTestWorkManager(context,Configuration.Builder().setExecutor(java.util.concurrent.Executor{it.run()}).build())
        try {
            UsageWork.reconcile(context,source,UsageAccess.GRANTED)
            val manager=WorkManager.getInstance(context)
            val first=manager.getWorkInfosForUniqueWork(UsageWork.NAME).get(5,TimeUnit.SECONDS).single()
            UsageWork.reconcile(context,source,UsageAccess.GRANTED)
            assertEquals(first.id,manager.getWorkInfosForUniqueWork(UsageWork.NAME).get(5,TimeUnit.SECONDS).single().id)
            assertEquals(0,reader.reads)
            UsageWork.reconcile(context,source,UsageAccess.NEEDS_ACCESS)
            assertTrue(manager.getWorkInfosForUniqueWork(UsageWork.NAME).get(5,TimeUnit.SECONDS).all{it.state==WorkInfo.State.CANCELLED})
            UsageWork.reconcile(context,source,UsageAccess.GRANTED)
            UsageWork.reconcile(context,store.setCollectionEnabled(false,5000),UsageAccess.GRANTED)
            assertTrue(manager.getWorkInfosForUniqueWork(UsageWork.NAME).get(5,TimeUnit.SECONDS).all{it.state==WorkInfo.State.CANCELLED})
        } finally {WorkManagerTestInitHelper.closeWorkDatabase()}
    }
    @Test fun collectionDoesNotChangeTheSelectedHistoricalDay()=runBlocking {
        enabled();now=4000;val repo=runtime.repository()
        val past=UsageRequest("past","phone",LocalDate.of(1969,12,31),"UTC",now)
        repo.select(past);runtime.collector.collect(now);repo.reloadArchive()
        assertEquals(past,repo.state.value.request)
        assertNull(repo.state.value.payload)
        assertEquals(1000L,store.readDay(request())!!.observedForegroundMs)
    }
}
