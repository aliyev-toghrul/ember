package dev.toghrul.ember.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class UsageExportStoreTest {
    private val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),EmberDatabase::class.java).build()
    private var now=100L
    private val store=UsageStore(db,"phone"){ClockReading(now,now,1)}
    @After fun close(){db.close()}
    private suspend fun capture(start:Long,end:Long) {
        val source=store.source();val range=UsageRange(start,end)
        val replay=replayUsage(listOf(UsageEvent(start+10,"app","PrivateActivity",UsageEventType.RESUME),
            UsageEvent(end-10,"app","PrivateActivity",UsageEventType.PAUSE),
            UsageEvent(end-5,"app","PrivateOpenActivity",UsageEventType.RESUME)),range)
        val batch=UsageWindowBatch("phone",source.collectionEpochId,listOf(UsageWindowCapture(0,range,end,listOf(range),replay)),end,
            UsageStoredFrontier(replay.frontier,end,1,end,end,source.collectionEpochId,source.generation))
        store.replaceWindows(batch,source.generation,source.revision)
    }
    @Test fun selectedRangeClipsEveryEpochWithoutExportingPrivateReplayContext()=runBlocking {
        store.ensureLocal(UsageSettings("phone",enabled=true,consentStartMs=10,collectionEpochId="first"));capture(10,100)
        store.setCollectionEnabled(false,120);store.setCollectionEnabled(true,150);now=200;capture(150,200)
        val selected=UsageRange(50,180);val snapshot=store.exportSnapshot(selected)
        assertEquals(selected,snapshot.selectedRange)
        val source=snapshot.sources.single();assertEquals(store.source().revision,source.revision)
        assertEquals(2,source.windows.size)
        assertEquals(listOf(UsageRange(50,100),UsageRange(150,180)),source.windows.map {it.range})
        for(window in source.windows) {
            assertTrue(window.readRanges.all {intersectUsage(it,window.range)==it})
            assertTrue(window.intervals.all {intersectUsage(it.range,window.range)==it.range})
        }
        val text=UsageExportCodec.encode(snapshot).toString(Charsets.UTF_8)
        assertFalse(text.contains("PrivateActivity"));assertFalse(text.contains("PrivateOpenActivity"));assertFalse(text.contains("provisionalFloorMs"));assertFalse(text.contains("\"frontier\""))
        store.clearUsage(250)
        assertTrue(store.exportSnapshot(UsageRange(0,250)).sources.single().windows.isEmpty())
    }
}
