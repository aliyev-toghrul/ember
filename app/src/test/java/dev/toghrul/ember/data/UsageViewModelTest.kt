package dev.toghrul.ember.data

import android.app.Application
import android.os.Looper
import androidx.room.Room
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.domain.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class UsageViewModelTest {
    @Test fun archiveControlsAreObservedOnlyWhileResumedAndReconciledOnReturn() {
        val app=ApplicationProvider.getApplicationContext<Application>()
        val db=Room.inMemoryDatabaseBuilder(app,EmberDatabase::class.java).build()
        val clock={ClockReading(1000,1000,1)}
        val usage=UsageStore(db,"phone",clock)
        runBlocking {usage.ensureLocal(UsageSettings("phone"))}
        val reader=object:UsageReader {
            override fun access()=UsageAccess.GRANTED
            override suspend fun read(request:UsageReadRequest):UsageReadResult=error("Archive observation must not query Android")
            override fun label(packageName:String):String?=null
        }
        val model=UsageViewModel(app,{}) {UsageRepository.create(reader,usage,clock)}
        val owner=ViewModelStore();owner.put("usage",model)
        try {
            model.onResume();await {model.state.value.problem?.code==UsageProblemCode.COLLECTION_OFF}
            runBlocking {usage.setCollectionEnabled(true,2000)}
            await {model.enabled.value}
            model.onPause();pump()
            runBlocking {usage.clearUsage(3000)}
            repeat(3){pump()}
            assertTrue(model.enabled.value)
            model.onResume();await {!model.enabled.value && model.state.value.access==UsageAccess.OFF}
        } finally {owner.clear();db.close()}
    }
    @Test fun failedInitializationCanBeRetriedWithoutRebuildingAnAcceptedRepository() {
        val app=ApplicationProvider.getApplicationContext<Application>()
        val attempts=AtomicInteger()
        val db=Room.inMemoryDatabaseBuilder(app,EmberDatabase::class.java).build()
        val model=UsageViewModel(app,{}) {
            if(attempts.incrementAndGet()==1) error("temporary preferences failure")
            val reader=object:UsageReader {
                override fun access()=UsageAccess.GRANTED
                override suspend fun read(request:UsageReadRequest):UsageReadResult=error("Off collection must not read")
                override fun label(packageName:String):String?=null
            }
            val prefs=object:UsagePreferences {
                var settings=UsageSettings("phone")
                override fun read()=settings
                override fun write(value:UsageSettings){settings=value}
            }
            val clock={ClockReading(1000,1000,1)}
            val usage=UsageStore(db,"phone",clock)
            usage.ensureLocal(prefs.read())
            UsageRepository.create(reader,usage,clock)
        }
        val store=ViewModelStore();store.put("usage",model)
        try {
            model.refresh()
            await {model.state.value.problem?.code==UsageProblemCode.STORE_FAILED}
            model.refresh()
            await {attempts.get()==2 && model.state.value.problem?.code==UsageProblemCode.COLLECTION_OFF}
            model.refresh();pump()
            assertEquals(2,attempts.get());assertEquals(UsageAccess.OFF,model.state.value.access)
        } finally {store.clear();db.close()}
    }
    private fun pump(){shadowOf(Looper.getMainLooper()).idle();Thread.sleep(10)}
    private fun await(condition:()->Boolean) {
        val until=System.nanoTime()+5_000_000_000L
        while(System.nanoTime()<until && !condition()) pump()
        assertTrue("Expected initialization state did not arrive",condition())
    }
}
