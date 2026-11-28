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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class BackupV5Test {
    @Test fun v5RoundTripPreservesAllV11TaskSessionFieldsAndAllSixNewTables() {
        val cat = CategoryRecord("c1", "Research")
        val localTask = TaskRecord(
            id = "t-local",
            name = "Draft SAP",
            categoryId = "c1",
            createdAt = 100L,
            priority = TaskPriority.HIGH.value,
            dueDate = "2026-12-01",
        )
        val googleTask = TaskRecord(
            id = "t-google",
            name = "Read paper",
            createdAt = 200L,
            priority = TaskPriority.URGENT.value,
            dueDate = "2026-12-03",
            sourceProvider = TaskSourceProvider.GOOGLE_TASKS,
            externalTaskId = "gtask-123",
            externalListId = "glist-1",
            externalEtag = "\"etag-1\"",
            externalUpdatedAtMs = 300L,
            externalDeleted = false,
            externalHidden = false,
            lastSyncedAtMs = 400L,
        )
        val session = SessionRecord(
            id = "s1",
            taskId = "t-local",
            status = SessionStatus.FINISHED,
            kind = SessionKind.FOCUS,
            durationMs = 1_500_000L,
            remainingMs = 0L,
            startedAtMs = 1000L,
            endedAtMs = 1_600_000L,
            activeSlot = null,
            reviewed = true,
            timingMode = TimingMode.COUNTDOWN,
            activeDurationMs = 1_400_000L,
            breakDurationMs = 100_000L,
            interruptionCount = 2,
            expectedDurationMs = 1_200_000L,
            difficultyRating = 4,
            focusRating = 5,
            startingEnergy = 3,
            endingEnergy = 4,
            outcome = SessionOutcome.PROGRESSED,
            hybridGoalTag = HybridGoalTag.LEARNING_OUTPUT,
        )
        val snapshot = Snapshot(
            version = CURRENT_BACKUP_VERSION,
            categories = listOf(cat),
            tasks = listOf(localTask, googleTask),
            sessions = listOf(session),
            preferences = listOf(TaskPreferencesRecord("t-local", focusMinutes = 25)),
            sessionIntervals = listOf(
                SessionIntervalRecord("i1", "s1", SessionIntervalKind.ACTIVE, 1000L, 1_401_000L),
                SessionIntervalRecord("i2", "s1", SessionIntervalKind.BREAK, 1_401_000L, 1_501_000L, "Stretch"),
            ),
            availableTimeEntries = listOf(
                AvailableTimeEntryRecord("a1", "2026-11-28", 10_000L, 20_000L, 90, "Morning block", 500L),
            ),
            googleTaskLists = listOf(
                GoogleTaskListRecord("glist-1", "Inbox", "\"list-etag\"", 300L, 400L),
            ),
            syncStates = listOf(
                SyncStateRecord("GOOGLE_TASKS", "2026-11-28T00:00:00Z", 400L, "OK", null),
            ),
            experimentConfigs = listOf(
                ExperimentConfigRecord(
                    id = "default",
                    startDate = "2026-11-28",
                    primaryDays = 30,
                    plannedEndDate = "2026-12-27",
                    extensionCount = 0,
                    status = ExperimentStatus.ACTIVE,
                    hardwareMode = ExperimentHardwareMode.STANDARD,
                    createdAtMs = 100L,
                    updatedAtMs = 200L,
                ),
            ),
            dailyCheckins = listOf(
                DailyCheckinRecord("2026-11-28", DailyCheckinStatus.ACTIVE_LOGGED, "Good start", 100L, 200L),
            ),
        )

        val encoded = BackupCodec.encode(snapshot)
        val decoded = BackupCodec.decode(encoded)
        assertEquals(snapshot, decoded)
    }

    @Test fun v5AllowsArbitraryPositiveDurationsStopwatchAndManualLog() {
        val task = TaskRecord("t1", "Deep study", createdAt = 1L)
        val shortCountdown = SessionRecord(
            id = "s-short",
            taskId = "t1",
            status = SessionStatus.FINISHED,
            durationMs = 30_000L,
            remainingMs = 0L,
            startedAtMs = 100L,
            endedAtMs = 30_100L,
            activeSlot = null,
            timingMode = TimingMode.COUNTDOWN,
            activeDurationMs = 30_000L,
        )
        val longCountdown = SessionRecord(
            id = "s-long",
            taskId = "t1",
            status = SessionStatus.FINISHED,
            durationMs = 240L * 60_000L,
            remainingMs = 0L,
            startedAtMs = 100_000L,
            endedAtMs = 100_000L + 240L * 60_000L,
            activeSlot = null,
            timingMode = TimingMode.COUNTDOWN,
            activeDurationMs = 240L * 60_000L,
        )
        val stopwatch = SessionRecord(
            id = "s-watch",
            taskId = "t1",
            status = SessionStatus.RUNNING,
            durationMs = 0L,
            remainingMs = 0L,
            startedAtMs = 200_000L,
            activeSlot = 1,
            timingMode = TimingMode.OPEN_STOPWATCH,
        )
        val manual = SessionRecord(
            id = "s-manual",
            taskId = "t1",
            status = SessionStatus.FINISHED,
            durationMs = 17L * 60_000L,
            remainingMs = 0L,
            startedAtMs = 300_000L,
            endedAtMs = 300_000L + 17L * 60_000L,
            activeSlot = null,
            timingMode = TimingMode.MANUAL_LOG,
            activeDurationMs = 17L * 60_000L,
        )
        val snapshot = Snapshot(
            version = 5,
            tasks = listOf(task),
            sessions = listOf(shortCountdown, longCountdown, stopwatch, manual),
            preferences = listOf(TaskPreferencesRecord("t1", focusMinutes = 240)),
        )
        assertEquals(snapshot, BackupCodec.decode(BackupCodec.encode(snapshot)))
    }

    @Test fun v1ThroughV4BackupsIncludingSyntheticCoreImportCleanlyWithNullCovariatesAndDerivedActiveDuration() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EmberDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            db.usageDao().saveSource(UsageSourceRecord("dev-1"))
            val store = EmberStore(db) { ClockReading(2_000_000L, 2_000_000L, 1) }

            val v1 = """{"version":1,"categories":[{"id":"c1","name":"ML"}],"tasks":[{"id":"t1","name":"Study","categoryId":"c1","createdAt":1}],"completions":[{"taskId":"t1","date":"2026-11-01","zone":"UTC"}]}"""
            val v2 = """{"version":2,"categories":[],"tasks":[{"id":"t1","name":"Study","createdAt":1}],"completions":[],"sessions":[{"id":"s1","taskId":"t1","status":"FINISHED","kind":"FOCUS","durationMs":3000000,"remainingMs":0,"startedAtMs":10,"endedAtMs":3000010,"activeSlot":null,"generation":"g1"}],"preferences":[]}"""
            val v3 = """{"version":3,"categories":[],"tasks":[{"id":"t1","name":"Study","createdAt":1}],"completions":[],"sessions":[],"preferences":[],"nextSteps":[{"id":"n1","taskId":"t1","text":"Next","createdAtMs":10}]}"""
            val v4 = """{"version":4,"categories":[],"tasks":[{"id":"t1","name":"Study","createdAt":1}],"completions":[],"sessions":[{"id":"s1","taskId":"t1","status":"CANCELLED","kind":"FOCUS","durationMs":3000000,"remainingMs":2500000,"startedAtMs":10,"endedAtMs":500010,"activeSlot":null,"generation":"g1"}],"preferences":[],"nextSteps":[],"outcomes":[],"milestones":[],"workRecords":[],"recallPrompts":[],"recallAttempts":[]}"""
            val syntheticCore = requireNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/synthetic_core_backup_v4.json"))
                .bufferedReader()
                .use { it.readText() }

            store.restore(BackupCodec.decode(v1))
            assertEquals(CURRENT_BACKUP_VERSION, db.dao().snapshot().version)
            assertEquals("dev-1", db.usageDao().sources().single().deviceId)

            store.restore(BackupCodec.decode(v2))
            val s2 = db.dao().sessions().single()
            assertEquals(3_000_000L, s2.activeDurationMs)
            assertNull(s2.breakDurationMs)
            assertNull(s2.difficultyRating)

            store.restore(BackupCodec.decode(v3))
            assertEquals("Next", db.dao().nextSteps().single().text)

            store.restore(BackupCodec.decode(v4))
            assertEquals(500_000L, db.dao().sessions().single().activeDurationMs)

            store.restore(BackupCodec.decode(syntheticCore))
            val imported = db.dao().snapshot()
            assertEquals(CURRENT_BACKUP_VERSION, imported.version)
            val synSession = imported.sessions.single()
            assertEquals(SessionStatus.INTERRUPTED, synSession.status)
            assertNull(synSession.activeSlot)
            assertEquals(3_000_000L - 2_029_736L, synSession.activeDurationMs)
            assertNull(synSession.breakDurationMs)
            assertNull(synSession.focusRating)
            assertNull(synSession.outcome)
            assertEquals("dev-1", db.usageDao().sources().single().deviceId)
        } finally {
            db.close()
        }
    }

    @Test fun v1ThroughV4ValidationStillRejectsOutOfRangeLegacyDurations() {
        val task = TaskRecord("t1", "Legacy", createdAt = 1L)
        val overCapSession = SessionRecord(
            id = "s1",
            taskId = "t1",
            status = SessionStatus.FINISHED,
            durationMs = 181L * 60_000L,
            remainingMs = 0L,
            startedAtMs = 10L,
            endedAtMs = 10L + 181L * 60_000L,
            activeSlot = null,
        )
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.validate(Snapshot(version = 4, tasks = listOf(task), sessions = listOf(overCapSession)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.validate(
                Snapshot(
                    version = 4,
                    tasks = listOf(task),
                    preferences = listOf(TaskPreferencesRecord("t1", focusMinutes = 181)),
                ),
            )
        }
    }

    @Test fun v5ValidationRejectsInvalidRatingsManualLogWithActiveSlotDuplicateGoogleIdsAndLocalExternalIds() {
        val task = TaskRecord("t1", "Study", createdAt = 1L)
        val finished = SessionRecord(
            id = "s1",
            taskId = "t1",
            status = SessionStatus.FINISHED,
            durationMs = 600_000L,
            remainingMs = 0L,
            startedAtMs = 100L,
            endedAtMs = 600_100L,
            activeSlot = null,
        )
        val badSnapshots = listOf(
            Snapshot(tasks = listOf(task.copy(priority = 5))),
            Snapshot(tasks = listOf(task.copy(dueDate = "2026-02-30"))),
            Snapshot(tasks = listOf(task.copy(sourceProvider = TaskSourceProvider.LOCAL, externalTaskId = "ext-1"))),
            Snapshot(tasks = listOf(task.copy(sourceProvider = TaskSourceProvider.GOOGLE_TASKS, externalTaskId = null))),
            Snapshot(
                tasks = listOf(
                    task.copy(id = "g1", sourceProvider = TaskSourceProvider.GOOGLE_TASKS, externalTaskId = "dup"),
                    task.copy(id = "g2", name = "Other", sourceProvider = TaskSourceProvider.GOOGLE_TASKS, externalTaskId = "dup"),
                ),
            ),
            Snapshot(tasks = listOf(task), sessions = listOf(finished.copy(difficultyRating = 6))),
            Snapshot(tasks = listOf(task), sessions = listOf(finished.copy(focusRating = 0))),
            Snapshot(tasks = listOf(task), sessions = listOf(finished.copy(startingEnergy = 6))),
            Snapshot(tasks = listOf(task), sessions = listOf(finished.copy(endingEnergy = 0))),
            Snapshot(
                tasks = listOf(task),
                sessions = listOf(
                    finished.copy(
                        timingMode = TimingMode.MANUAL_LOG,
                        status = SessionStatus.RUNNING,
                        activeSlot = 1,
                        endedAtMs = null,
                    ),
                ),
            ),
            Snapshot(
                tasks = listOf(task),
                sessions = listOf(finished),
                sessionIntervals = listOf(SessionIntervalRecord("i1", "missing", SessionIntervalKind.ACTIVE, 10L)),
            ),
            Snapshot(
                availableTimeEntries = listOf(AvailableTimeEntryRecord("a1", "2026-11-28", availableMinutes = 0, createdAtMs = 1L)),
            ),
            Snapshot(
                experimentConfigs = listOf(
                    ExperimentConfigRecord(
                        startDate = "2026-11-28",
                        plannedEndDate = "2026-11-20",
                        createdAtMs = 1L,
                        updatedAtMs = 2L,
                    ),
                ),
            ),
            Snapshot(
                dailyCheckins = listOf(
                    DailyCheckinRecord("2026-11-28", DailyCheckinStatus.REST_DAY, recordedAtMs = 10L, updatedAtMs = 5L),
                ),
            ),
        )
        badSnapshots.forEach { bad ->
            assertThrows(IllegalArgumentException::class.java) { BackupCodec.validate(bad) }
        }
    }

    @Test fun v5ExportContainsZeroOAuthSecretsOrTokens() {
        val snapshot = Snapshot(
            syncStates = listOf(SyncStateRecord("GOOGLE_TASKS", "2026-11-28T00:00:00Z", 100L, "OK", null)),
        )
        val encoded = BackupCodec.encode(snapshot)
        assertFalse(encoded.contains("accessToken"))
        assertFalse(encoded.contains("refreshToken"))
        assertFalse(encoded.contains("clientSecret"))
        assertFalse(encoded.contains("idToken"))

        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.validate(
                Snapshot(
                    syncStates = listOf(
                        SyncStateRecord("GOOGLE_TASKS", null, 100L, "ERROR", "Failed with Bearer ya29.secret"),
                    ),
                ),
            )
        }
    }

    @Test fun legacyFlexibleTimingModeInJsonDecodesToCountdown() {
        val json = """
            {
              "version": 5,
              "categories": [],
              "tasks": [{"id":"t1","name":"Study","createdAt":1}],
              "completions": [],
              "sessions": [{
                "id":"s1","taskId":"t1","status":"FINISHED","kind":"FOCUS",
                "durationMs":1200000,"remainingMs":0,"startedAtMs":10,"endedAtMs":1200010,
                "activeSlot":null,"generation":"g1","timingMode":"FLEXIBLE"
              }],
              "preferences": [],
              "nextSteps": [],
              "outcomes": [],
              "milestones": [],
              "workRecords": [],
              "recallPrompts": [],
              "recallAttempts": [],
              "sessionIntervals": [],
              "availableTimeEntries": [],
              "googleTaskLists": [],
              "syncStates": [],
              "experimentConfigs": [],
              "dailyCheckins": []
            }
        """.trimIndent()
        val decoded = BackupCodec.decode(json)
        assertEquals(TimingMode.COUNTDOWN, decoded.sessions.single().timingMode)
    }
}
