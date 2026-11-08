package dev.toghrul.ember.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class NextStepStoreTest {
    private lateinit var db: EmberDatabase
    private lateinit var store: EmberStore
    private var now = ClockReading(1000, 1000, 1)
    @Before fun open() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), EmberDatabase::class.java).allowMainThreadQueries().build()
        store = EmberStore(db) { now }
        db.dao().saveTask(TaskRecord("a", "Learning", createdAt = 1))
        db.dao().saveTask(TaskRecord("b", "Coding", createdAt = 2))
    }
    @After fun close() { db.close() }
    private suspend fun current(taskId: String = "a") = db.dao().nextSteps().single { it.taskId == taskId && it.activeSlot != null }

    @Test fun stepsAreTaskScopedAndSavingIdenticalTextDoesNotAddHistory() = runBlocking {
        store.setNextStep("a", "  Derive the gradient  ", null)
        val a = current()
        store.setNextStep("b", "Write the failing test", null)
        store.setNextStep("a", "Derive the gradient", a)
        assertEquals(2, db.dao().nextSteps().size)
        assertEquals("Derive the gradient", current().text)
        assertEquals("Write the failing test", current("b").text)
        assertTrue(db.dao().completions().isEmpty())
        assertTrue(db.dao().sessions().isEmpty())
    }

    @Test fun replaceClearAndFinishPreserveHistoryWithoutChangingDailyNotes() = runBlocking {
        db.dao().complete(CompletionRecord("a", "2026-01-01", "UTC", "Keep this note"))
        val completions = db.dao().completions()
        store.setNextStep("a", "First step", null)
        val first = current()
        now = now.copy(wallMs = 2000)
        store.setNextStep("a", "Second step", first)
        val second = current()
        now = now.copy(wallMs = 3000)
        store.setNextStep("a", "", second)
        assertTrue(db.dao().nextSteps().none { it.activeSlot != null })
        store.setNextStep("a", "Third step", null)
        val third = current()
        store.finishNextStep(third)
        val history = db.dao().nextSteps()
        assertEquals(3, history.size)
        assertTrue(history.all { it.activeSlot == null && it.closedAtMs != null })
        assertEquals("Third step", history.single { it.completed }.text)
        assertEquals(2000L, history.single { it.id == first.id }.closedAtMs)
        assertEquals(completions, db.dao().completions())
        assertTrue(db.dao().sessions().isEmpty())
    }

    @Test fun staleEditorAndOldDoneActionCannotChangeANewerStep() = runBlocking {
        store.setNextStep("a", "Original", null)
        val original = current()
        store.setNextStep("a", "Newer", original)
        val before = db.dao().snapshot()
        assertTrue(runCatching { store.setNextStep("a", "Stale edit", original) }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { store.finishNextStep(original) }.exceptionOrNull() is IllegalArgumentException)
        assertEquals(before, db.dao().snapshot())
    }

    @Test fun restoringDifferentTextWithTheSameIdInvalidatesAnOpenEditor() = runBlocking {
        store.setNextStep("a", "Before import", null)
        val original = current()
        val replacement = store.snapshot().copy(nextSteps = listOf(original.copy(text = "Restored content")))
        store.restore(replacement)
        assertTrue(runCatching { store.setNextStep("a", "Old draft", original) }.exceptionOrNull() is IllegalArgumentException)
        assertEquals("Restored content", current().text)
    }

    @Test fun invalidTextAndInvalidRestoreLeaveExistingDataUntouched() = runBlocking {
        store.setNextStep("a", "Keep me", null)
        val before = db.dao().snapshot()
        assertTrue(runCatching { store.setNextStep("a", "x".repeat(301), current()) }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { store.restore(before.copy(nextSteps = listOf(current().copy(taskId = "missing")))) }.exceptionOrNull() is IllegalArgumentException)
        assertEquals(before, db.dao().snapshot())
    }

    @Test fun archivedTaskIsReadOnlyAndUnarchivingKeepsItsStep() = runBlocking {
        store.setNextStep("a", "Resume here", null)
        val step = current()
        store.archive("a", true)
        assertTrue(runCatching { store.setNextStep("a", "Changed", step) }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { store.finishNextStep(step) }.exceptionOrNull() is IllegalArgumentException)
        store.archive("a", false)
        assertEquals(step, current())
    }

    @Test fun concurrentEditorsCannotCreateTwoCurrentSteps() = runBlocking {
        val results = coroutineScope {
            listOf("One", "Two").map { text -> async { runCatching { store.setNextStep("a", text, null) } } }.awaitAll()
        }
        assertEquals(1, results.count { it.isSuccess })
        assertEquals(1, db.dao().nextSteps().size)
        assertNotNull(current())
    }

    @Test fun currentAndCompletedHistorySurviveClosingAndReopening() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "next-step-${UUID.randomUUID()}.db"
        var persisted = Room.databaseBuilder(context, EmberDatabase::class.java, name).build()
        try {
            persisted.dao().saveTask(TaskRecord("a", "Learning", createdAt = 1))
            var service = EmberStore(persisted) { now }
            service.setNextStep("a", "Finished work", null)
            service.finishNextStep(persisted.dao().nextSteps().single())
            service.setNextStep("a", "Continue tomorrow", null)
            val before = persisted.dao().nextSteps()
            persisted.close()
            persisted = Room.databaseBuilder(context, EmberDatabase::class.java, name).build()
            service = EmberStore(persisted) { now }
            assertEquals(before, persisted.dao().nextSteps())
            val decoded = BackupCodec.decode(BackupCodec.encode(service.snapshot()))
            service.restore(decoded)
            assertEquals(before, persisted.dao().nextSteps())
            assertTrue(persisted.dao().completions().isEmpty())
        } finally { persisted.close(); context.deleteDatabase(name) }
    }
}
