package dev.toghrul.ember.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class UsageMigrationTest {
    @Test fun populatedV4UpgradeAndReopenPreserveEveryCoreRecordAndKeepUsageEmpty() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "usage-migration-${UUID.randomUUID()}.db"
        val path = context.getDatabasePath(name).also { it.parentFile!!.mkdirs() }
        val before = Snapshot(
            categories = listOf(CategoryRecord("learn","Learning")),
            tasks = listOf(TaskRecord("task","ML practice","Description stays","learn",1,2,3)),
            completions = listOf(CompletionRecord("task","2026-11-14","Asia/Baku","Keep completion λ")),
            sessions = listOf(
                SessionRecord("active","task",status=SessionStatus.PAUSED,remainingMs=123_000,startedAtMs=5000,
                    bootCount=3,title="Active title",note="Active note",generation="active-generation"),
                SessionRecord("saved","task",status=SessionStatus.CANCELLED,remainingMs=600_000,startedAtMs=2000,
                    endedAtMs=3000,title="Saved title",note="Saved note",generation="saved-generation",activeSlot=null,reviewed=true),
                SessionRecord("reference","task",status=SessionStatus.FINISHED,remainingMs=0,startedAtMs=1000,
                    endedAtMs=1500,title="Reference title",note="Reference note",generation="reference-generation",activeSlot=null,reviewed=true)),
            preferences = listOf(TaskPreferencesRecord("task",25,600,true,"preference-revision",12000,
                deliveryDate="2026-11-14",deliveredCount=1,suppressedDate="2026-11-14")),
            nextSteps = listOf(NextStepRecord("next","task","Keep next step",4000)),
            outcomes = listOf(OutcomeRecord("outcome","task","Keep outcome")),
            milestones = listOf(MilestoneRecord("milestone","outcome","Keep milestone","Done means checked",0,currentSlot=1)),
            workRecords = listOf(WorkRecord("saved","milestone","First step","Expected result","Blocker","Own work",
                Assistance.REVIEW,"https://example.invalid/artifact","reference",7000,"work-revision")),
            recallPrompts = listOf(RecallPromptRecord("question","saved","Why?","Because","2026-11-16",revision="question-revision")),
            recallAttempts = listOf(RecallAttemptRecord("attempt","question","Why?","Because","My answer",false,RecallAssessment.RECALLED,8000)),
        )
        val schema = Json.parseToJsonElement(File("schemas/dev.toghrul.ember.data.EmberDatabase/4.json").readText()).jsonObject["database"]!!.jsonObject
        val payload = Json.parseToJsonElement(BackupCodec.encode(before)).jsonObject
        val tables = linkedMapOf("categories" to "categories","tasks" to "tasks","completions" to "completions",
            "sessions" to "sessions","preferences" to "task_preferences","nextSteps" to "next_steps",
            "outcomes" to "outcomes","milestones" to "milestones","workRecords" to "work_records",
            "recallPrompts" to "recall_prompts","recallAttempts" to "recall_attempts")
        SQLiteDatabase.openOrCreateDatabase(path,null).use { old ->
            old.execSQL("PRAGMA foreign_keys=ON")
            val tableColumns = mutableMapOf<String, Set<String>>()
            schema["entities"]!!.jsonArray.forEach { element ->
                val entity = element.jsonObject
                val table = entity["tableName"]!!.jsonPrimitive.content
                tableColumns[table] = entity["fields"]!!.jsonArray.map { it.jsonObject["columnName"]!!.jsonPrimitive.content }.toSet()
                old.execSQL(entity["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}",table))
                entity["indices"]?.jsonArray?.forEach { index -> old.execSQL(index.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}",table)) }
            }
            schema["setupQueries"]!!.jsonArray.forEach { old.execSQL(it.jsonPrimitive.content) }
            for ((field,table) in tables) for (element in payload[field]!!.jsonArray) {
                val allowedCols = tableColumns[table]!!
                val row = element.jsonObject.filterKeys { it in allowedCols }
                val values: Array<Any?> = row.values.map { item ->
                    if (item is JsonNull) null else item.jsonPrimitive.let { value ->
                        when {
                            value.booleanOrNull != null -> if(value.boolean) 1L else 0L
                            value.isString -> value.content
                            else -> value.long
                        }
                    }
                }.toTypedArray()
                val columns = row.keys.joinToString(",") { "`$it`" }
                val placeholders = row.keys.joinToString(",") { "?" }
                old.execSQL("INSERT INTO `$table` ($columns) VALUES ($placeholders)",values)
            }
            old.version = 4
        }
        var db = Room.databaseBuilder(context,EmberDatabase::class.java,name).addMigrations(MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7).build()
        val expected = before.copy(
            version = CURRENT_BACKUP_VERSION,
            sessions = before.sessions.map {
                when (it.id) {
                    "saved" -> it.copy(activeDurationMs = 2_400_000L)
                    "reference" -> it.copy(activeDurationMs = 3_000_000L)
                    else -> it
                }
            },
        )
        try {
            assertEquals(expected, db.dao().snapshot())
            assertTrue(db.usageDao().sources().isEmpty())
            assertEquals(0,db.usageDao().windowCount("phone"))
            assertEquals("active-generation",db.dao().sessions().single { it.activeSlot==1 }.generation)
            assertTrue(db.dao().preferences().single().reminderEnabled)
            db.close()
            db = Room.databaseBuilder(context,EmberDatabase::class.java,name).build()
            assertEquals(expected, db.dao().snapshot())
            assertEquals(CURRENT_BACKUP_VERSION, BackupCodec.decode(BackupCodec.encode(db.dao().snapshot())).version)
            assertTrue(db.usageDao().sources().isEmpty())
        } finally { db.close();context.deleteDatabase(name) }
    }
}
