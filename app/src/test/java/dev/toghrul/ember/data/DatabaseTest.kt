package dev.toghrul.ember.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class DatabaseTest {
    private lateinit var db: EmberDatabase
    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), EmberDatabase::class.java)
            .allowMainThreadQueries().build()
    }
    @After fun close() { db.close() }

    @Test fun repeatedCompletionEarnsOnlyOneCredit() = runBlocking {
        db.dao().saveTask(TaskRecord("a", "ML", createdAt = 1))
        val e = CompletionRecord("a", "2026-01-01", "UTC")
        db.dao().complete(e); db.dao().complete(e)
        assertEquals(1, db.dao().snapshot().completions.size)
        db.dao().undo("a", "2026-01-01")
        assertTrue(db.dao().snapshot().completions.isEmpty())
    }
    @Test fun invalidRestoreLeavesExistingDataUntouched() = runBlocking {
        db.dao().saveTask(TaskRecord("a", "Original", createdAt = 1))
        val before = db.dao().snapshot()
        try { db.dao().restore(Snapshot(tasks = listOf(TaskRecord("b", " ")))); fail("Invalid restore accepted") }
        catch (_: IllegalArgumentException) { }
        assertEquals(before, db.dao().snapshot())
    }
    @Test fun successfulRestoreReplacesAllTables() = runBlocking {
        db.dao().saveTask(TaskRecord("old", "Old", createdAt = 1))
        val replacement = Snapshot(categories = listOf(CategoryRecord("c", "Learning")),
            tasks = listOf(TaskRecord("new", "New", categoryId = "c", createdAt = 1)),
            completions = listOf(CompletionRecord("new", "2026-01-01", "UTC")))
        db.dao().restore(replacement)
        assertEquals(replacement, db.dao().snapshot())
    }
    @Test fun archivingPreservesCompletionHistory() = runBlocking {
        val task = TaskRecord("a", "ML", createdAt = 1)
        db.dao().saveTask(task); db.dao().complete(CompletionRecord("a", "2026-01-01", "UTC"))
        db.dao().saveTask(task.copy(archived = true))
        assertEquals(1, db.dao().snapshot().completions.size)
        assertTrue(db.dao().snapshot().tasks.single().archived)
    }
    @Test fun savedHistorySurvivesClosingAndReopeningDatabase() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val name = "persistence-${java.util.UUID.randomUUID()}.db"
        var persisted = Room.databaseBuilder(context, EmberDatabase::class.java, name).build()
        try {
            persisted.dao().saveTask(TaskRecord("a", "ML", createdAt = 1))
            persisted.dao().complete(CompletionRecord("a", "2026-01-01", "UTC", "Saved note"))
            persisted.close()
            persisted = Room.databaseBuilder(context, EmberDatabase::class.java, name).build()
            val restored = persisted.dao().snapshot()
            assertEquals("ML", restored.tasks.single().name)
            assertEquals("Saved note", restored.completions.single().note)
        } finally { persisted.close(); context.deleteDatabase(name) }
    }
}
