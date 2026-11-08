package dev.toghrul.ember.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class StreakPersistenceTest {
    @Test fun missedTaskResetsIndependentlyAcrossReopenAndRestartsAtOne() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "streaks-${UUID.randomUUID()}.db"
        var db = Room.databaseBuilder(context, EmberDatabase::class.java, name).build()
        var day = LocalDate.of(2026, 10, 1)
        fun reading() = ClockReading(day.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), 1000, 1)
        try {
            var store = EmberStore(db, ::reading)
            val a = TaskRecord("a", "Reading", createdAt = 1)
            val b = TaskRecord("b", "Coding", createdAt = 2)
            db.dao().saveTask(a); db.dao().saveTask(b)
            repeat(4) {
                store.setCompleted("a", true)
                store.setCompleted("b", true)
                day = day.plusDays(1)
            }
            store.setCompleted("b", true)
            day = day.plusDays(1)
            var history = db.dao().completions()
            assertEquals(TaskStats(0, 4, 4, false), statistics(a, history, day))
            assertEquals(TaskStats(5, 5, 5, false), statistics(b, history, day))
            db.close()
            db = Room.databaseBuilder(context, EmberDatabase::class.java, name).build()
            store = EmberStore(db, ::reading)
            assertEquals(history, db.dao().completions())
            assertEquals(TaskStats(0, 4, 4, false), statistics(a, db.dao().completions(), day))
            store.setCompleted("a", true)
            store.setCompleted("a", true)
            history = db.dao().completions()
            assertEquals(TaskStats(1, 4, 5, true), statistics(a, history, day))
            assertEquals(TaskStats(5, 5, 5, false), statistics(b, history, day))
            store.setCompleted("a", false)
            assertEquals(TaskStats(0, 4, 4, false), statistics(a, db.dao().completions(), day))
            assertEquals(TaskStats(5, 5, 5, false), statistics(b, db.dao().completions(), day))
        } finally { db.close(); context.deleteDatabase(name) }
    }
}
