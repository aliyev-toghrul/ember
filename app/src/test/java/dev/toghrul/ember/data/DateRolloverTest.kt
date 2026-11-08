package dev.toghrul.ember.data

import android.app.Application
import android.content.Intent
import android.os.Looper
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.util.TimeZone
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 35])
class DateRolloverTest {
    @Test fun changedLocalDateResetsOnlyMissedTaskWithoutAnyCheckIn() = runBlocking {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        val originalZone = TimeZone.getDefault()
        val owner = ViewModelStore()
        var collector: Job? = null
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("GMT-12:00"))
            val oldDay = LocalDate.now()
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+14:00"))
            val newDay = LocalDate.now()
            assertTrue(newDay > oldDay)
            TimeZone.setDefault(TimeZone.getTimeZone("GMT-12:00"))
            val app = ApplicationProvider.getApplicationContext<Application>()
            val dao = EmberStore.get(app).dao
            val a = TaskRecord(UUID.randomUUID().toString(), "Missed task", createdAt = 1)
            val b = TaskRecord(UUID.randomUUID().toString(), "Continued task", createdAt = 2)
            dao.saveTask(a); dao.saveTask(b)
            for (date in listOf(oldDay.minusDays(2), oldDay.minusDays(1))) {
                dao.complete(CompletionRecord(a.id, date.toString(), "UTC"))
            }
            var date = oldDay.minusDays(2)
            while (date <= newDay) {
                dao.complete(CompletionRecord(b.id, date.toString(), "UTC"))
                date = date.plusDays(1)
            }
            val model = ViewModelProvider(owner, ViewModelProvider.AndroidViewModelFactory(app))[EmberViewModel::class.java]
            collector = launch(dispatcher) { model.state.collect() }
            val before = withTimeout(10_000) { model.state.first { !it.loading && it.tasks.any { t -> t.id == b.id } } }
            assertEquals(oldDay, before.today)
            assertEquals(2, statistics(a, before.completions, before.today).current)

            TimeZone.setDefault(TimeZone.getTimeZone("GMT+14:00"))
            app.sendBroadcast(Intent(Intent.ACTION_TIMEZONE_CHANGED))
            shadowOf(Looper.getMainLooper()).idle()
            dispatcher.scheduler.runCurrent()
            assertEquals("Visible local day must refresh without completing any task", newDay, model.state.value.today)
            val after = model.state.value
            assertEquals(TaskStats(0, 2, 2, false), statistics(a, after.completions, after.today))
            assertTrue(statistics(b, after.completions, after.today).current >= 4)
            assertEquals(before.completions, after.completions)

            TimeZone.setDefault(TimeZone.getTimeZone("GMT-12:00"))
            app.sendBroadcast(Intent(Intent.ACTION_TIME_CHANGED))
            shadowOf(Looper.getMainLooper()).idle()
            dispatcher.scheduler.runCurrent()
            assertEquals(oldDay, model.state.value.today)
            assertEquals(2, statistics(a, model.state.value.completions, model.state.value.today).current)
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+14:00"))
            app.sendBroadcast(Intent(Intent.ACTION_DATE_CHANGED))
            shadowOf(Looper.getMainLooper()).idle()
            dispatcher.scheduler.runCurrent()
            assertEquals(newDay, model.state.value.today)
        } finally {
            collector?.cancelAndJoin()
            owner.clear()
            TimeZone.setDefault(originalZone)
            Dispatchers.resetMain()
        }
    }
}
