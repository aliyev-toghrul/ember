package dev.toghrul.ember.data

import android.content.Context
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
import java.io.StringWriter

@RunWith(RobolectricTestRunner::class)
class DataLifecycleManagerTest {
    private lateinit var db: EmberDatabase
    private lateinit var store: EmberStore
    private var nowWall = 1_795_000_000_000L

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, EmberDatabase::class.java).allowMainThreadQueries().build()
        store = EmberStore(db) { ClockReading(nowWall, 1000L, 1) }
    }

    @After fun tearDown() { db.close() }

    @Test fun exportsFullJsonAndCsvWithOptionalAnonymizationAndDeletesAtomically() = runBlocking {
        store.dao.saveCategory(CategoryRecord("c1", "Core"))
        store.dao.saveTask(TaskRecord("t1", "Study", categoryId = "c1", createdAt = 1L))
        store.dao.saveTask(TaskRecord("t2", "=HYPERLINK(\"x\")", createdAt = 2L))
        store.dao.saveSession(SessionRecord("s1", "t1", SessionStatus.FINISHED, durationMs = 1_200_000L, remainingMs = 0L, startedAtMs = 1000L, endedAtMs = 1_201_000L, activeSlot = null, activeDurationMs = 1_200_000L))
        store.dao.saveAvailableTimeEntry(AvailableTimeEntryRecord("a1", "2026-11-28", availableMinutes = 45, createdAtMs = 2000L))
        store.dao.saveSyncState(SyncStateRecord(GOOGLE_TASKS_PROVIDER, null, nowWall, "ERROR", "Failed with Bearer ya29.supersecret"))

        val usageDao = db.usageDao()
        usageDao.saveSource(UsageSourceRecord("phone", "This phone", "PHONE", "c", USAGE_METRIC, 1, 1, 1, "ep", true, 0, 0, false, true, 0))
        usageDao.saveWindow(UsageWindowRecord("phone", "ep", 0L, 0L, 3_600_000L, 3_600_000L, 3_600_000L, 1L, 1L, 1, "{}"))
        usageDao.insertIntervals(listOf(UsageIntervalRecord("phone", "ep", 0L, "e".repeat(64), 1000L, 2000L, "com.private.messenger", false)))

        var prefsCleared = false
        val manager = DataLifecycleManager(store) { prefsCleared = true }

        val jsonOut = StringWriter()
        manager.exportFullArchiveJson(jsonOut, anonymizePackages = true, exportedAtMs = nowWall)
        val jsonText = jsonOut.toString()
        assertFalse("Raw package must be anonymized", jsonText.contains("com.private.messenger"))
        assertTrue(jsonText.contains("pkg_"))
        assertFalse("Secrets must be redacted before export", jsonText.contains("ya29."))

        val csvOut = StringWriter()
        manager.exportFullArchiveCsv(csvOut, anonymizePackages = false, exportedAtMs = nowWall)
        val csvText = csvOut.toString()
        assertTrue(csvText.contains("[sessions]"))
        assertTrue(csvText.contains("[usage_intervals]"))
        assertTrue(csvText.contains("com.private.messenger"))
        assertFalse("Formula cell must be neutralised", csvText.contains(",=HYPERLINK"))
        assertTrue(csvText.contains("\"'=HYPERLINK(\"\"x\"\")\""))

        // Wrong token must fail without deleting anything
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { manager.deleteAllUserData("WRONG") }
        }
        assertEquals(2, store.dao.tasks().size)

        // Exact confirmation token deletes all core, V1.1, and usage data atomically
        val res = manager.deleteAllUserData(DataLifecycleManager.DELETE_CONFIRMATION_TOKEN, atMs = nowWall)
        assertTrue(res.completelyCleared)
        assertTrue(prefsCleared)
        assertEquals(nowWall, usageDao.localSource()!!.readFloorMs)
        assertFalse(usageDao.localSource()!!.enabled)
    }
}
