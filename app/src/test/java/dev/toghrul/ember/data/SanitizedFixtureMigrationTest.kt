package dev.toghrul.ember.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.domain.TaskSourceProvider
import dev.toghrul.ember.domain.TimingMode
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class SanitizedFixtureMigrationTest {
    private fun copyFixtureToDbPath(context: Context, resourcePath: String, dbName: String): File {
        val target = context.getDatabasePath(dbName).also { it.parentFile!!.mkdirs() }
        val stream = requireNotNull(javaClass.classLoader?.getResourceAsStream(resourcePath)) {
            "Missing test resource: $resourcePath"
        }
        stream.use { input -> target.outputStream().use { output -> input.copyTo(output) } }
        return target
    }

    private fun expectedCurrentIdentityHash(): String =
        Json.parseToJsonElement(File("schemas/dev.toghrul.ember.data.EmberDatabase/7.json").readText())
            .jsonObject["database"]!!
            .jsonObject["identityHash"]!!
            .jsonPrimitive
            .content

    @Test fun sanitizedBefore050V4MigratesThroughV5ToV6WithZeroDataLoss() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "sanitized-v4-${UUID.randomUUID()}.db"
        copyFixtureToDbPath(context, "fixtures/before_0_5_0_v4_sanitized.db", name)

        var db = Room.databaseBuilder(context, EmberDatabase::class.java, name)
            .addMigrations(MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
            .build()
        try {
            val snapshot = db.dao().snapshot()
            assertEquals(CURRENT_BACKUP_VERSION, snapshot.version)
            assertEquals(3, snapshot.categories.size)
            assertEquals(5, snapshot.tasks.size)
            assertEquals(12, snapshot.completions.size)
            assertEquals(4, snapshot.sessions.size)
            assertEquals(5, snapshot.preferences.size)
            assertEquals(0, snapshot.nextSteps.size)
            assertEquals(1, snapshot.outcomes.size)
            assertEquals(1, snapshot.milestones.size)
            assertEquals(1, snapshot.workRecords.size)
            assertEquals(0, snapshot.recallPrompts.size)
            assertEquals(0, snapshot.recallAttempts.size)

            assertEquals(1, snapshot.tasks.count { it.categoryId == null })
            assertEquals(3, snapshot.tasks.count { it.description == "" })
            snapshot.tasks.forEach { task ->
                assertEquals(2, task.priority)
                assertNull(task.dueDate)
                assertEquals(TaskSourceProvider.LOCAL, task.sourceProvider)
                assertNull(task.externalTaskId)
                assertFalse(task.externalDeleted)
                assertFalse(task.externalHidden)
            }

            val byStart = snapshot.sessions.sortedBy { it.startedAtMs }
            assertEquals(listOf(5203L, 3000000L, 3000000L, 3099L), byStart.map { it.activeDurationMs })
            assertNotEquals(
                listOf(5202L, 3025134L, 3008245L, 3098L),
                byStart.map { it.activeDurationMs },
            )
            byStart.forEach { s ->
                assertEquals(TimingMode.COUNTDOWN, s.timingMode)
                assertNull(s.breakDurationMs)
                assertNull(s.interruptionCount)
                assertNull(s.expectedDurationMs)
                assertNull(s.difficultyRating)
                assertNull(s.focusRating)
                assertNull(s.startingEnergy)
                assertNull(s.endingEnergy)
                assertNull(s.outcome)
                assertNull(s.hybridGoalTag)
            }

            val raw = db.openHelper.writableDatabase
            raw.query("PRAGMA integrity_check").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("ok", c.getString(0))
            }
            raw.query("PRAGMA foreign_key_check").use { c ->
                assertFalse("Expected zero FK violations", c.moveToFirst())
            }
            raw.query("PRAGMA user_version").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(7, c.getInt(0))
            }
            raw.query("SELECT identity_hash FROM room_master_table WHERE id = 42").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(expectedCurrentIdentityHash(), c.getString(0))
            }

            db.close()
            db = Room.databaseBuilder(context, EmberDatabase::class.java, name).build()
            assertEquals(snapshot, db.dao().snapshot())
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun sanitizedAfter050V5MigratesToV6PreservingUsageSourceAndReminders() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "sanitized-v5-${UUID.randomUUID()}.db"
        copyFixtureToDbPath(context, "fixtures/after_0_5_0_v5_sanitized.db", name)

        val db = Room.databaseBuilder(context, EmberDatabase::class.java, name)
            .addMigrations(MIGRATION_5_6, MIGRATION_6_7)
            .build()
        try {
            val snapshot = db.dao().snapshot()
            assertEquals(4, snapshot.sessions.size)
            assertEquals(
                listOf(5203L, 3000000L, 3000000L, 3099L),
                snapshot.sessions.sortedBy { it.startedAtMs }.map { it.activeDurationMs },
            )
            assertTrue(snapshot.preferences.any { it.nextReminderAtMs == 1794805800000L })

            val sources = db.usageDao().sources()
            assertEquals(1, sources.size)
            val src = sources.single()
            assertEquals(1, src.localSlot)
            assertFalse(src.enabled)
            assertEquals(1792141200000L, src.retainedFromMs)
            assertEquals(1792141200000L, src.processedThroughMs)
            assertNull(src.frontierJson)
            assertNull(src.lastProblem)

            val raw = db.openHelper.writableDatabase
            raw.query("PRAGMA integrity_check").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("ok", c.getString(0))
            }
            raw.query("PRAGMA foreign_key_check").use { c ->
                assertFalse("Expected zero FK violations", c.moveToFirst())
            }
            raw.query("PRAGMA user_version").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(7, c.getInt(0))
            }
            raw.query("SELECT identity_hash FROM room_master_table WHERE id = 42").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(expectedCurrentIdentityHash(), c.getString(0))
            }
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun failedMigration5To6RollsBackAtomically() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "sanitized-rollback-${UUID.randomUUID()}.db"
        val dbFile = copyFixtureToDbPath(context, "fixtures/after_0_5_0_v5_sanitized.db", name)

        val failingMigration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_5_6.migrate(db)
                db.execSQL("SELECT * FROM missing_table_to_force_rollback")
            }
        }

        val db = Room.databaseBuilder(context, EmberDatabase::class.java, name)
            .addMigrations(failingMigration, MIGRATION_6_7)
            .build()
        try {
            var threw = false
            try {
                runBlocking { db.dao().tasks() }
            } catch (_: SQLiteException) {
                threw = true
            }
            assertTrue("Failing migration must throw SQLiteException", threw)
        } finally {
            db.close()
        }

        SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY).use { raw ->
            assertEquals(5, raw.version)
            raw.rawQuery("SELECT identity_hash FROM room_master_table WHERE id = 42", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("f1e88ff8e977a18117106e86b0c5032f", c.getString(0))
            }
            raw.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name='session_intervals'", null).use { c ->
                assertFalse("session_intervals must not exist after rollback", c.moveToFirst())
            }
            raw.rawQuery("PRAGMA table_info(tasks)", null).use { c ->
                val cols = buildList {
                    while (c.moveToNext()) add(c.getString(1))
                }
                assertFalse("tasks.priority must not exist after rollback", "priority" in cols)
            }
            fun count(table: String): Int = raw.rawQuery("SELECT COUNT(*) FROM $table", null).use { c ->
                assertTrue(c.moveToFirst())
                c.getInt(0)
            }
            assertEquals(3, count("categories"))
            assertEquals(5, count("tasks"))
            assertEquals(12, count("completions"))
            assertEquals(4, count("sessions"))
            assertEquals(5, count("task_preferences"))
            assertEquals(1, count("usage_sources"))
        }
        context.deleteDatabase(name)
    }
}
