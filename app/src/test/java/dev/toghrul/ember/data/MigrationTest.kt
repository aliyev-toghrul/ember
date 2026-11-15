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
        val migrated = Room.databaseBuilder(context, EmberDatabase::class.java,name).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build()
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
        val migrated = Room.databaseBuilder(context, EmberDatabase::class.java, name).addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build()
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
        var db = Room.databaseBuilder(context, EmberDatabase::class.java, name).addMigrations(MIGRATION_3_4, MIGRATION_4_5).build()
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
}
