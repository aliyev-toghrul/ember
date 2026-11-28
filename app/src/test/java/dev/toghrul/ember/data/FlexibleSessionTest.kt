package dev.toghrul.ember.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class FlexibleSessionTest {
    private lateinit var db: EmberDatabase
    private lateinit var store: EmberStore
    private val t0 = 1_792_663_200_000L
    private var now = ClockReading(t0, 1_000, 2)

    @Before fun open() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), EmberDatabase::class.java).allowMainThreadQueries().build()
        store = EmberStore(db) { now }
        db.dao().saveTask(TaskRecord("t", "ML", createdAt = 1))
    }
    @After fun close() { db.close() }

    private fun advance(minutes: Int) {
        now = now.copy(wallMs = now.wallMs + minutes * 60_000L, elapsedMs = now.elapsedMs + minutes * 60_000L)
    }
    private suspend fun session() = db.dao().sessions().single()
    private fun start(mode: TimingMode = TimingMode.COUNTDOWN, minutes: Int = 25) = runBlocking {
        assertEquals(CommandResult.Applied, store.dispatch(SessionCommand.Start("t", minutes, mode = mode), now))
        session()
    }

    @Test fun stopwatchExcludesBreaksAndInterruptions() = runBlocking {
        var s = start(TimingMode.OPEN_STOPWATCH)
        advance(20); store.dispatch(SessionCommand.Pause(s.id, s.generation), now); s = session()
        advance(5); store.dispatch(SessionCommand.Resume(s.id, s.generation), now); s = session()
        advance(10); store.dispatch(SessionCommand.Pause(s.id, s.generation, interrupted = true), now); s = session()
        advance(2); store.dispatch(SessionCommand.Resume(s.id, s.generation), now); s = session()
        advance(200); store.dispatch(SessionCommand.Finish(s.id, s.generation), now); s = session()
        assertEquals(SessionStatus.FINISHED, s.status)
        assertEquals(230 * 60_000L, s.activeDurationMs)
        assertEquals(5 * 60_000L, s.breakDurationMs)
        assertEquals(1, s.interruptionCount)
        assertEquals(now.wallMs, s.endedAtMs)
        assertNull(s.activeSlot)
        assertTrue(db.dao().sessionIntervals(s.id).all { it.endedAtMs != null })
        assertTrue(db.dao().completions().isEmpty())
        BackupCodec.validate(store.snapshot())
    }

    @Test fun stopwatchNeverExpiresAndSurvivesReboot() = runBlocking {
        val s = start(TimingMode.OPEN_STOPWATCH)
        advance(400)
        assertEquals(CommandResult.Ignored, store.dispatch(SessionCommand.Expire(s.id, s.generation), now))
        assertEquals(400 * 60_000L, elapsedMillis(session(), now))
        assertEquals(400 * 60_000L, elapsedMillis(session(), now.copy(bootCount = 3, elapsedMs = 5)))
    }

    @Test fun earlyFinishRecordsActualActiveTime() = runBlocking {
        val s = start(minutes = 50)
        advance(17); store.dispatch(SessionCommand.Finish(s.id, s.generation), now)
        val done = session()
        assertEquals(17 * 60_000L, done.activeDurationMs)
        assertEquals(17 * 60_000L, elapsedMillis(done, now))
        assertEquals(3_000_000L, done.durationMs)
        assertEquals(0L, done.breakDurationMs)
        assertTrue(done.alertClaimed)
        BackupCodec.validate(store.snapshot())
    }

    @Test fun lateExpiryEndsAtDeadlineNotAtDelivery() = runBlocking {
        val s = start(minutes = 25)
        advance(40); store.dispatch(SessionCommand.Expire(s.id, s.generation), now)
        assertEquals(t0 + 25 * 60_000L, session().endedAtMs)
        assertEquals(25 * 60_000L, session().activeDurationMs)
    }

    @Test fun longCountdownIsAccepted() = runBlocking {
        assertEquals(300 * 60_000L, start(minutes = 300).durationMs)
    }

    @Test fun manualLogDoesNotOccupyTimerAndKeepsSkippedValuesNull() = runBlocking {
        val running = start()
        val result = store.dispatch(SessionCommand.LogManual("t", t0 - 3_600_000L, 35, CheckInValues(difficulty = 4)), now)
        assertEquals(CommandResult.Applied, result)
        val logged = db.dao().sessions().single { it.id != running.id }
        assertEquals(TimingMode.MANUAL_LOG, logged.timingMode)
        assertNull(logged.activeSlot)
        assertEquals(35 * 60_000L, logged.activeDurationMs)
        assertEquals(4, logged.difficultyRating)
        assertNull(logged.focusRating)
        assertNull(logged.breakDurationMs)
        assertNull(logged.interruptionCount)
        assertEquals("", db.dao().workRecords().single { it.sessionId == logged.id }.firstStep)
        BackupCodec.validate(store.snapshot())
    }

    @Test fun manualLogInTheFutureIsRejected() = runBlocking {
        try { store.dispatch(SessionCommand.LogManual("t", t0, 10), now); fail("Future work accepted") }
        catch (_: IllegalArgumentException) { }
        assertTrue(db.dao().sessions().isEmpty())
    }

    @Test fun checkInStoresOnlyAnsweredValuesAndValidatesRange() = runBlocking {
        val s = start()
        store.dispatch(SessionCommand.CheckIn(s.id, CheckInValues(focus = 5, outcome = SessionOutcome.COMPLETED_TASK)), now)
        assertEquals(5, session().focusRating)
        assertNull(session().startingEnergy)
        assertFalse(db.dao().tasks().single().archived)
        assertTrue(db.dao().completions().isEmpty())
        store.dispatch(SessionCommand.CheckIn(s.id, CheckInValues()), now)
        assertNull(session().focusRating)
        try { store.dispatch(SessionCommand.CheckIn(s.id, CheckInValues(focus = 0)), now); fail("Rating 0 accepted") }
        catch (_: IllegalArgumentException) { }
    }

    @Test fun backupOfRunningStopwatchRestoresAsInterruptedWithRecordedTime() = runBlocking {
        start(TimingMode.OPEN_STOPWATCH)
        advance(12)
        val decoded = BackupCodec.decode(BackupCodec.encode(store.snapshot()))
        advance(500); store.restore(decoded)
        val restored = session()
        assertEquals(SessionStatus.INTERRUPTED, restored.status)
        assertEquals(12 * 60_000L, restored.activeDurationMs)
        assertEquals(t0 + 12 * 60_000L, db.dao().sessionIntervals(restored.id).single().endedAtMs)
    }

    @Test fun sessionStartedBeforeIntervalsKeepsBreaksUnknown() = runBlocking {
        db.dao().saveSession(SessionRecord("old", "t", startedAtMs = t0, segmentElapsedMs = now.elapsedMs, bootCount = 2, deadlineWallMs = t0 + 3_000_000, generation = "g"))
        advance(10); store.dispatch(SessionCommand.Pause("old", "g"), now)
        var s = session()
        advance(1); store.dispatch(SessionCommand.Resume("old", s.generation), now); s = session()
        advance(1); store.dispatch(SessionCommand.Finish("old", s.generation), now)
        assertNull(session().breakDurationMs)
        assertNull(session().interruptionCount)
        assertEquals(11 * 60_000L, session().activeDurationMs)
    }
}
