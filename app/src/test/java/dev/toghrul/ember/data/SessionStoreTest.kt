package dev.toghrul.ember.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class SessionStoreTest {
    private lateinit var db: EmberDatabase
    private lateinit var store: EmberStore
    private var now = ClockReading(1792663200000L, 1000, 2)
    @Before fun open() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), EmberDatabase::class.java).allowMainThreadQueries().build()
        store = EmberStore(db) { now }
        db.dao().saveTask(TaskRecord("t", "ML", createdAt = 1))
        db.dao().saveTask(TaskRecord("b", "Coding", createdAt = 2))
    }
    @After fun close() { db.close() }
    private suspend fun start(): SessionRecord {
        store.dispatch(SessionCommand.Start("t", 50), now)
        return db.dao().sessions().single()
    }
    @Test fun doubleStartHasOneWinner() = runBlocking {
        coroutineScope { awaitAll(async { store.dispatch(SessionCommand.Start("t", 50), now) }, async { store.dispatch(SessionCommand.Start("b", 50), now) }) }
        assertEquals(1, db.dao().sessions().size)
        assertEquals(3_000_000L, db.dao().sessions().single().remainingMs)
    }
    @Test fun pauseResumeRejectsOldGenerationAndExcludesPausedTime() = runBlocking {
        val s = start(); now = now.copy(wallMs = now.wallMs + 600_000, elapsedMs = 601000)
        store.dispatch(SessionCommand.Pause(s.id, s.generation), now)
        val paused = db.dao().sessions().single()
        now = now.copy(wallMs = now.wallMs + 600_000, elapsedMs = 1201000)
        store.dispatch(SessionCommand.Resume(s.id, paused.generation), now)
        store.dispatch(SessionCommand.Pause(s.id, s.generation), now)
        assertEquals(SessionStatus.RUNNING, db.dao().sessions().single().status)
        assertEquals(2_400_000L, db.dao().sessions().single().remainingMs)
    }
    @Test fun timerExpiryNeverChecksInAndDuplicateExpiryFinishesOnce() = runBlocking {
        val s = start(); now = now.copy(elapsedMs = 3_001_000, wallMs = now.wallMs + 3_000_000)
        repeat(2) { store.dispatch(SessionCommand.Expire(s.id, s.generation), now) }
        assertEquals(SessionStatus.FINISHED, db.dao().sessions().single().status)
        assertNull(db.dao().sessions().single().activeSlot)
        assertTrue(db.dao().completions().isEmpty())
    }
    @Test fun titledNotebookEntrySurvivesFinishAndReviewDoesNotOverwriteDailyNote() = runBlocking {
        val s = start()
        store.dispatch(SessionCommand.SaveNote(s.id, "Gradient descent", "Derive the update rule."), now)
        now = now.copy(elapsedMs = 3_001_000, wallMs = now.wallMs + 3_000_000)
        store.dispatch(SessionCommand.Expire(s.id, s.generation), now)
        val date = java.time.Instant.ofEpochMilli(now.wallMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
        db.dao().complete(CompletionRecord("t", date, "UTC", "Original daily note"))
        store.dispatch(SessionCommand.Review(s.id, true), now)
        now = now.copy(wallMs = now.wallMs + 86_400_000)
        store.dispatch(SessionCommand.Review(s.id, true), now)
        assertEquals(1, db.dao().completions().size)
        assertEquals("Original daily note", db.dao().completions().single().note)
        assertEquals("Gradient descent", db.dao().sessions().single().title)
        assertEquals("Derive the update rule.", db.dao().sessions().single().note)
    }
    @Test fun cancellationRetainsActualElapsedAndBreakNeverCreditsTask() = runBlocking {
        val s = start(); now = now.copy(elapsedMs = 61000, wallMs = now.wallMs + 60000)
        store.dispatch(SessionCommand.Cancel(s.id, s.generation), now)
        assertEquals(60_000L, db.dao().sessions().single().durationMs - db.dao().sessions().single().remainingMs)
        store.dispatch(SessionCommand.StartBreak("t"), now)
        val b = db.dao().sessions().first { it.kind == SessionKind.BREAK }
        assertEquals(600_000L, b.durationMs)
        now = now.copy(elapsedMs = 661000, wallMs = now.wallMs + 600000)
        store.dispatch(SessionCommand.Expire(b.id,b.generation), now)
        store.dispatch(SessionCommand.Review(b.id,true), now)
        assertTrue(db.dao().completions().isEmpty())
    }
    @Test fun restoreInterruptsActiveWorkDisablesRemindersAndRejectsStaleAction() = runBlocking {
        val s = start()
        store.savePreferences("t", 50, 120, true)
        now = now.copy(elapsedMs = 61000, wallMs = now.wallMs + 60000)
        val backup = store.snapshot()
        store.restore(backup)
        val imported = db.dao().sessions().single()
        assertEquals(SessionStatus.INTERRUPTED, imported.status)
        assertEquals(2_940_000L, imported.remainingMs)
        assertNull(imported.activeSlot)
        assertFalse(db.dao().preferences().single().reminderEnabled)
        store.dispatch(SessionCommand.Resume(s.id,s.generation),now)
        assertEquals(SessionStatus.INTERRUPTED, db.dao().sessions().single().status)
    }
    @Test fun preferencesPreserveDailySuppressionAcrossEdits() = runBlocking {
        start()
        store.savePreferences("t", 50, 120, true)
        assertNotNull(db.dao().preferences().single().suppressedDate)
        assertNull(db.dao().preferences().single().followUpAtMs)
    }
    @Test fun oldReminderCannotStartAfterRestoreOrSkip() = runBlocking {
        store.savePreferences("t",50,120,true)
        val p = db.dao().preferences().single()
        val day = java.time.Instant.ofEpochMilli(now.wallMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
        store.skipToday("t")
        store.dispatch(SessionCommand.StartReminder("t",p.revision,day),now)
        assertTrue(db.dao().sessions().isEmpty())
        store.restore(store.snapshot())
        store.dispatch(SessionCommand.StartReminder("t",p.revision,day),now)
        assertTrue(db.dao().sessions().isEmpty())
    }

    @Test fun reviewCrossingMidnightCreditsConfirmationDateOnly() = runBlocking {
        val zone=java.time.ZoneId.systemDefault()
        val startAt=java.time.LocalDate.of(2026,10,22).atTime(23,30).atZone(zone).toInstant().toEpochMilli()
        now=ClockReading(startAt,1000,2)
        val s=start()
        now=now.copy(wallMs=startAt+3_000_000,elapsedMs=3_001_000)
        store.dispatch(SessionCommand.Expire(s.id,s.generation),now)
        store.dispatch(SessionCommand.Review(s.id,true),now)
        assertEquals("2026-10-23",db.dao().completions().single().date)
    }
    @Test fun savedNotebookAndPausedTimerSurviveClosingAndReopening() = runBlocking {
        val context=androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val name="sessions-${java.util.UUID.randomUUID()}.db"
        var persisted=androidx.room.Room.databaseBuilder(context,EmberDatabase::class.java,name).build()
        try {
            persisted.dao().saveTask(TaskRecord("t","ML",createdAt=1))
            val service=EmberStore(persisted){now}
            service.dispatch(SessionCommand.Start("t",50),now)
            val s=persisted.dao().sessions().single()
            service.dispatch(SessionCommand.SaveNote(s.id,"Linear algebra","Review eigenvectors"),now)
            service.dispatch(SessionCommand.Pause(s.id,s.generation),now)
            persisted.close()
            persisted=androidx.room.Room.databaseBuilder(context,EmberDatabase::class.java,name).build()
            val restored=persisted.dao().sessions().single()
            assertEquals("Linear algebra",restored.title)
            assertEquals("Review eigenvectors",restored.note)
            assertEquals(SessionStatus.PAUSED,restored.status)
            assertEquals(3_000_000L,restored.remainingMs)
        } finally { persisted.close(); context.deleteDatabase(name) }
    }

}
