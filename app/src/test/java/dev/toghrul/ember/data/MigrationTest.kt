package dev.toghrul.ember.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class MigrationTest {
    @Test fun v1MigrationPreservesEveryOriginalColumn() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-${java.util.UUID.randomUUID()}.db"
        val path = context.getDatabasePath(name).also { it.parentFile!!.mkdirs() }
        val schema = Json.parseToJsonElement(File("schemas/dev.toghrul.ember.data.EmberDatabase/1.json").readText()).jsonObject["database"]!!.jsonObject
        SQLiteDatabase.openOrCreateDatabase(path, null).use { old ->
            schema["entities"]!!.jsonArray.forEach { e ->
                val obj = e.jsonObject
                old.execSQL(obj["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", obj["tableName"]!!.jsonPrimitive.content))
                obj["indices"]?.jsonArray?.forEach { i -> old.execSQL(i.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}",obj["tableName"]!!.jsonPrimitive.content)) }
            }
            schema["setupQueries"]!!.jsonArray.forEach { old.execSQL(it.jsonPrimitive.content) }
            old.execSQL("INSERT INTO categories VALUES ('c','Learning')")
            old.execSQL("INSERT INTO tasks VALUES ('t','ML','Description','c',1,1,2,1)")
            old.execSQL("INSERT INTO completions VALUES ('t','2026-01-01','UTC','Permanent note')")
            old.version = 1
        }
        val migrated = Room.databaseBuilder(context, EmberDatabase::class.java,name).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7).build()
        try {
            assertEquals("Permanent note", migrated.dao().completions().single().note)
            val task = migrated.dao().tasks().single()
            assertEquals("Description",task.description); assertEquals("c",task.categoryId)
            assertTrue(task.archived); assertEquals(1,task.icon); assertEquals(2,task.accent)
            assertTrue(migrated.dao().sessions().isEmpty())
            assertTrue(migrated.dao().preferences().isEmpty())
            assertTrue(migrated.dao().nextSteps().isEmpty())
        } finally { migrated.close(); context.deleteDatabase(name) }
    }
    @Test fun v2MigrationPreservesNotebookTimerPreferencesAndDailyHistory() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-v2-${java.util.UUID.randomUUID()}.db"
        val path = context.getDatabasePath(name).also { it.parentFile!!.mkdirs() }
        val schema = Json.parseToJsonElement(File("schemas/dev.toghrul.ember.data.EmberDatabase/2.json").readText()).jsonObject["database"]!!.jsonObject
        SQLiteDatabase.openOrCreateDatabase(path, null).use { old ->
            schema["entities"]!!.jsonArray.forEach { e ->
                val obj = e.jsonObject
                old.execSQL(obj["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", obj["tableName"]!!.jsonPrimitive.content))
                obj["indices"]?.jsonArray?.forEach { i -> old.execSQL(i.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", obj["tableName"]!!.jsonPrimitive.content)) }
            }
            schema["setupQueries"]!!.jsonArray.forEach { old.execSQL(it.jsonPrimitive.content) }
            old.execSQL("INSERT INTO categories VALUES ('c','Learning')")
            old.execSQL("INSERT INTO tasks VALUES ('t','ML','Description','c',1,1,2,0)")
            old.execSQL("INSERT INTO completions VALUES ('t','2026-01-01','UTC','Permanent note')")
            old.execSQL("INSERT INTO sessions (id,taskId,status,kind,durationMs,remainingMs,startedAtMs,bootCount,title,note,generation,activeSlot,reviewed,alertClaimed) VALUES ('s','t','PAUSED','FOCUS',3000000,1200000,1000,2,'Saved topic','Saved session note','generation',1,0,0)")
            old.execSQL("INSERT INTO task_preferences (taskId,focusMinutes,reminderMinuteOfDay,reminderEnabled,revision,nextReminderAtMs,deliveredCount) VALUES ('t',50,600,1,'revision',5000,1)")
            old.version = 2
        }
        val migrated = Room.databaseBuilder(context, EmberDatabase::class.java, name).addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7).build()
        try {
            assertEquals("Permanent note", migrated.dao().completions().single().note)
            val session = migrated.dao().sessions().single()
            assertEquals("Saved topic", session.title)
            assertEquals("Saved session note", session.note)
            assertEquals(dev.toghrul.ember.domain.SessionStatus.PAUSED, session.status)
            assertEquals(1200000L, session.remainingMs)
            assertEquals(1, session.activeSlot)
            val preferences = migrated.dao().preferences().single()
            assertTrue(preferences.reminderEnabled)
            assertEquals(5000L, preferences.nextReminderAtMs)
            assertEquals("Description", migrated.dao().tasks().single().description)
            assertTrue(migrated.dao().nextSteps().isEmpty())
        } finally { migrated.close(); context.deleteDatabase(name) }
    }
    @Test fun v3UpgradeAndReopenPreserveNextStepAndNewWork() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-v3-${java.util.UUID.randomUUID()}.db"
        val path = context.getDatabasePath(name).also { it.parentFile!!.mkdirs() }
        val schema = Json.parseToJsonElement(File("schemas/dev.toghrul.ember.data.EmberDatabase/3.json").readText()).jsonObject["database"]!!.jsonObject
        SQLiteDatabase.openOrCreateDatabase(path, null).use { old ->
            schema["entities"]!!.jsonArray.forEach { e ->
                val obj = e.jsonObject
                old.execSQL(obj["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", obj["tableName"]!!.jsonPrimitive.content))
                obj["indices"]?.jsonArray?.forEach { i -> old.execSQL(i.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", obj["tableName"]!!.jsonPrimitive.content)) }
            }
            schema["setupQueries"]!!.jsonArray.forEach { old.execSQL(it.jsonPrimitive.content) }
            old.execSQL("INSERT INTO tasks VALUES ('t','ML','Original description',NULL,1,1,2,0)")
            old.execSQL("INSERT INTO next_steps VALUES ('n','t','Original next step',1000,NULL,0,1)")
            old.version = 3
        }
        var db = Room.databaseBuilder(context, EmberDatabase::class.java, name).addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7).build()
        try {
            assertEquals("Original next step", db.dao().nextSteps().single().text)
            assertEquals("Original description", db.dao().tasks().single().description)
            assertTrue(db.dao().workRecords().isEmpty())
            var store = EmberStore(db) { dev.toghrul.ember.domain.ClockReading(10000,10000,1) }
            store.createOutcome("t","Outcome","Milestone","Explain the result")
            store.dispatch(SessionCommand.Start("t",1,db.dao().milestones().single().id))
            val session = db.dao().sessions().single(); val work = db.dao().workRecords().single()
            store.saveWork(session,work,work.copy(blocker="Not finished"),"Topic","Saved text","Return here",db.dao().nextSteps().single { it.activeSlot != null })
            store.saveRecall(null,dev.toghrul.ember.domain.RecallPromptRecord("q",session.id,"Why?","Because",revision="r"))
            store.recordRecall(db.dao().recallPrompts().single(),"attempt","Reason",false,dev.toghrul.ember.domain.RecallAssessment.RECALLED,"2026-11-06")
            val before = db.dao().snapshot()
            db.close()
            db = Room.databaseBuilder(context, EmberDatabase::class.java, name).build()
            assertEquals(before,db.dao().snapshot())
            store = EmberStore(db) { dev.toghrul.ember.domain.ClockReading(11000,11000,1) }
            store.restore(BackupCodec.decode(BackupCodec.encode(store.snapshot())))
            assertEquals(before.workRecords,db.dao().workRecords())
            assertEquals(before.recallAttempts,db.dao().recallAttempts())
            assertNull(db.dao().sessions().single().activeSlot)
            assertEquals("Return here",db.dao().nextSteps().single { it.activeSlot != null }.text)
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun v5ToV6BackfillsActiveDurationOnlyOnTerminalSessionsAndPreservesNullCovariates() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-v5-${java.util.UUID.randomUUID()}.db"
        val path = context.getDatabasePath(name).also { it.parentFile!!.mkdirs() }
        val schema = Json.parseToJsonElement(File("schemas/dev.toghrul.ember.data.EmberDatabase/5.json").readText()).jsonObject["database"]!!.jsonObject
        SQLiteDatabase.openOrCreateDatabase(path, null).use { old ->
            schema["entities"]!!.jsonArray.forEach { e ->
                val obj = e.jsonObject
                val table = obj["tableName"]!!.jsonPrimitive.content
                old.execSQL(obj["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                obj["indices"]?.jsonArray?.forEach { i ->
                    old.execSQL(i.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                }
            }
            schema["setupQueries"]!!.jsonArray.forEach { old.execSQL(it.jsonPrimitive.content) }
            old.execSQL("INSERT INTO tasks VALUES ('t1','Task One','',NULL,100,0,0,0)")
            old.execSQL("INSERT INTO tasks VALUES ('t2','Task Two','',NULL,200,0,0,0)")
            // FINISHED: endedAtMs - startedAtMs = 3025134 (lag), durationMs - remainingMs = 3000000
            old.execSQL("INSERT INTO sessions VALUES ('s-fin','t1','FINISHED','FOCUS',3000000,0,1000,NULL,1,NULL,3026134,'Title','Note','g1',NULL,1,1)")
            // CANCELLED: durationMs - remainingMs = 5203
            old.execSQL("INSERT INTO sessions VALUES ('s-can','t1','CANCELLED','FOCUS',3000000,2994797,2000,NULL,1,NULL,7202,'','','g2',NULL,1,0)")
            // INTERRUPTED with skewed remainingMs > durationMs -> clamps to 0L
            old.execSQL("INSERT INTO sessions VALUES ('s-int','t1','INTERRUPTED','FOCUS',3000000,3500000,3000,NULL,1,NULL,4000,'','','g3',NULL,1,1)")
            // RUNNING: remains NULL
            old.execSQL("INSERT INTO sessions VALUES ('s-run','t2','RUNNING','FOCUS',3000000,1500000,4000,4000,1,3004000,NULL,'','','g4',1,0,0)")
            old.version = 5
        }
        val db = Room.databaseBuilder(context, EmberDatabase::class.java, name).addMigrations(MIGRATION_5_6, MIGRATION_6_7).build()
        try {
            val sessions = db.dao().sessions().associateBy { it.id }
            assertEquals(3_000_000L, sessions["s-fin"]!!.activeDurationMs)
            assertEquals(5_203L, sessions["s-can"]!!.activeDurationMs)
            assertEquals(0L, sessions["s-int"]!!.activeDurationMs)
            assertNull(sessions["s-run"]!!.activeDurationMs)

            sessions.values.forEach { s ->
                assertEquals(dev.toghrul.ember.domain.TimingMode.COUNTDOWN, s.timingMode)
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

            // Multiple LOCAL NULL externalTaskId tasks allowed; duplicate GOOGLE_TASKS externalTaskId rejected
            db.dao().saveTask(dev.toghrul.ember.domain.TaskRecord("t-local-1", "Local A"))
            db.dao().saveTask(dev.toghrul.ember.domain.TaskRecord("t-local-2", "Local B"))
            db.dao().saveTask(
                dev.toghrul.ember.domain.TaskRecord(
                    id = "t-g-1",
                    name = "Google 1",
                    sourceProvider = dev.toghrul.ember.domain.TaskSourceProvider.GOOGLE_TASKS,
                    externalTaskId = "ext-1",
                    externalListId = "list-1",
                ),
            )
            var duplicateFailed = false
            try {
                db.openHelper.writableDatabase.execSQL(
                    "INSERT INTO tasks (id, name, description, createdAt, icon, accent, archived, priority, sourceProvider, externalTaskId, externalDeleted, externalHidden) VALUES ('t-g-2', 'Google 2', '', 1, 0, 0, 0, 2, 'GOOGLE_TASKS', 'ext-1', 0, 0)",
                )
            } catch (_: android.database.sqlite.SQLiteConstraintException) {
                duplicateFailed = true
            }
            assertTrue("Duplicate externalTaskId must fail unique index", duplicateFailed)
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun v5ToV6NormalizesLegacyFlexibleTimingModeToCountdown() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-flex-${java.util.UUID.randomUUID()}.db"
        val db = Room.databaseBuilder(context, EmberDatabase::class.java, name).build()
        try {
            db.dao().saveTask(dev.toghrul.ember.domain.TaskRecord("t1", "Task One", createdAt = 1))
            db.openHelper.writableDatabase.execSQL(
                "INSERT INTO sessions (id,taskId,status,kind,durationMs,remainingMs,startedAtMs,bootCount,title,note,generation,activeSlot,reviewed,alertClaimed,timingMode) VALUES ('s-flex','t1','FINISHED','FOCUS',3000000,0,1000,1,'','','gen',NULL,1,1,'FLEXIBLE')",
            )
            val loaded = db.dao().sessions().single()
            assertEquals(dev.toghrul.ember.domain.TimingMode.COUNTDOWN, loaded.timingMode)
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }
}
