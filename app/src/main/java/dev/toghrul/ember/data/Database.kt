package dev.toghrul.ember.data

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.flow.Flow

@Dao
abstract class EmberDao {
    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE")
    abstract fun observeCategories(): Flow<List<CategoryRecord>>
    @Query("SELECT * FROM tasks ORDER BY createdAt, id")
    abstract fun observeTasks(): Flow<List<TaskRecord>>
    @Query("SELECT * FROM completions ORDER BY date, taskId")
    abstract fun observeCompletions(): Flow<List<CompletionRecord>>
    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE")
    abstract suspend fun categories(): List<CategoryRecord>
    @Query("SELECT * FROM tasks ORDER BY createdAt, id")
    abstract suspend fun tasks(): List<TaskRecord>
    @Query("SELECT * FROM completions ORDER BY date, taskId")
    abstract suspend fun completions(): List<CompletionRecord>
    @Query("SELECT id,name FROM tasks") abstract suspend fun dayTaskNames():List<DayTaskName>
    @Query("SELECT date,COUNT(*) AS count FROM completions WHERE date>=:first AND date<:next GROUP BY date")
    abstract suspend fun dayCompletionCounts(first:String,next:String):List<DayCompletionCount>
    @Query("SELECT * FROM completions WHERE date=:day ORDER BY taskId LIMIT 10001") abstract suspend fun dayCompletions(day:String):List<CompletionRecord>
    @Query("SELECT startedAtMs FROM sessions WHERE kind='FOCUS' AND startedAtMs>=:start AND startedAtMs<:end LIMIT 100001")
    abstract suspend fun daySessionTimes(start:Long,end:Long):List<Long>
    @Query("SELECT savedAtMs FROM work_records WHERE savedAtMs>=:start AND savedAtMs<:end LIMIT 100001")
    abstract suspend fun dayWorkTimes(start:Long,end:Long):List<Long>
    @Query("SELECT reviewedAtMs FROM recall_attempts WHERE reviewedAtMs>=:start AND reviewedAtMs<:end LIMIT 100001")
    abstract suspend fun dayRecallTimes(start:Long,end:Long):List<Long>
    @Query("SELECT * FROM sessions WHERE kind='FOCUS' AND startedAtMs>=:start AND startedAtMs<:end ORDER BY startedAtMs,id LIMIT 10001")
    abstract suspend fun daySessions(start:Long,end:Long):List<SessionRecord>
    @Query("SELECT * FROM work_records WHERE savedAtMs>=:start AND savedAtMs<:end ORDER BY savedAtMs,sessionId LIMIT 10001")
    abstract suspend fun dayWork(start:Long,end:Long):List<WorkRecord>
    @Query("SELECT * FROM recall_attempts WHERE reviewedAtMs>=:start AND reviewedAtMs<:end ORDER BY reviewedAtMs,id LIMIT 10001")
    abstract suspend fun dayRecall(start:Long,end:Long):List<RecallAttemptRecord>
    @Upsert abstract suspend fun saveTask(task: TaskRecord)
    @Insert abstract suspend fun saveCategory(category: CategoryRecord)
    @Insert(onConflict = OnConflictStrategy.IGNORE) abstract suspend fun complete(completion: CompletionRecord)
    @Query("DELETE FROM completions WHERE taskId = :taskId AND date = :date")
    abstract suspend fun undo(taskId: String, date: String)
    @Query("SELECT * FROM completions WHERE taskId = :taskId ORDER BY date")
    abstract suspend fun completionsForTask(taskId: String): List<CompletionRecord>
    /** Reopens a one-off (Google) task: removes every completion day. */
    @Query("DELETE FROM completions WHERE taskId = :taskId")
    abstract suspend fun clearCompletions(taskId: String)
    @Query("UPDATE completions SET note = :note WHERE taskId = :taskId AND date = :date")
    abstract suspend fun saveNote(taskId: String, date: String, note: String)
    @Query("SELECT * FROM sessions ORDER BY startedAtMs DESC, id")
    abstract fun observeSessions(): Flow<List<SessionRecord>>
    @Query("SELECT * FROM task_preferences")
    abstract fun observePreferences(): Flow<List<TaskPreferencesRecord>>
    @Query("SELECT * FROM sessions ORDER BY startedAtMs DESC, id")
    abstract suspend fun sessions(): List<SessionRecord>
    @Query("SELECT * FROM task_preferences")
    abstract suspend fun preferences(): List<TaskPreferencesRecord>
    @Upsert abstract suspend fun saveSession(session: SessionRecord)
    @Upsert abstract suspend fun savePreferences(preferences: TaskPreferencesRecord)
    @Query("SELECT * FROM next_steps ORDER BY createdAtMs DESC, id")
    abstract fun observeNextSteps(): Flow<List<NextStepRecord>>
    @Query("SELECT * FROM next_steps ORDER BY createdAtMs DESC, id")
    abstract suspend fun nextSteps(): List<NextStepRecord>
    @Upsert abstract suspend fun saveNextStep(step: NextStepRecord)
    @Query("DELETE FROM next_steps") protected abstract suspend fun clearNextSteps()
    @Query("DELETE FROM sessions") protected abstract suspend fun clearSessions()
    @Query("DELETE FROM task_preferences") protected abstract suspend fun clearPreferences()
    @Query("DELETE FROM completions") protected abstract suspend fun clearCompletions()
    @Query("DELETE FROM tasks") protected abstract suspend fun clearTasks()
    @Query("DELETE FROM categories") protected abstract suspend fun clearCategories()

    @Query("SELECT * FROM outcomes") abstract fun observeOutcomes(): Flow<List<OutcomeRecord>>
    @Query("SELECT * FROM outcomes") abstract suspend fun outcomes(): List<OutcomeRecord>
    @Upsert abstract suspend fun saveOutcome(record: OutcomeRecord)
    @Query("DELETE FROM outcomes") protected abstract suspend fun clearOutcomes()
    @Query("SELECT * FROM milestones") abstract fun observeMilestones(): Flow<List<MilestoneRecord>>
    @Query("SELECT * FROM milestones") abstract suspend fun milestones(): List<MilestoneRecord>
    @Upsert abstract suspend fun saveMilestone(record: MilestoneRecord)
    @Query("DELETE FROM milestones") protected abstract suspend fun clearMilestones()
    @Query("SELECT * FROM work_records") abstract fun observeWorkRecords(): Flow<List<WorkRecord>>
    @Query("SELECT * FROM work_records") abstract suspend fun workRecords(): List<WorkRecord>
    @Upsert abstract suspend fun saveWork(record: WorkRecord)
    @Query("DELETE FROM work_records") protected abstract suspend fun clearWorkRecords()
    @Query("SELECT * FROM recall_prompts") abstract fun observeRecallPrompts(): Flow<List<RecallPromptRecord>>
    @Query("SELECT * FROM recall_prompts") abstract suspend fun recallPrompts(): List<RecallPromptRecord>
    @Upsert abstract suspend fun saveRecallPrompt(record: RecallPromptRecord)
    @Query("DELETE FROM recall_prompts") protected abstract suspend fun clearRecallPrompts()
    @Query("SELECT * FROM recall_attempts") abstract fun observeRecallAttempts(): Flow<List<RecallAttemptRecord>>
    @Query("SELECT * FROM recall_attempts") abstract suspend fun recallAttempts(): List<RecallAttemptRecord>
    @Upsert abstract suspend fun saveRecallAttempt(record: RecallAttemptRecord)
    @Query("DELETE FROM recall_attempts") protected abstract suspend fun clearRecallAttempts()

    @Query("SELECT * FROM tasks WHERE sourceProvider = :provider AND externalTaskId = :externalTaskId LIMIT 1")
    abstract suspend fun taskByExternalId(provider: TaskSourceProvider, externalTaskId: String): TaskRecord?

    @Query("SELECT * FROM session_intervals WHERE sessionId = :sessionId ORDER BY startedAtMs, id")
    abstract fun observeSessionIntervals(sessionId: String): Flow<List<SessionIntervalRecord>>
    @Query("SELECT * FROM session_intervals WHERE sessionId = :sessionId ORDER BY startedAtMs, id")
    abstract suspend fun sessionIntervals(sessionId: String): List<SessionIntervalRecord>
    @Query("SELECT * FROM session_intervals ORDER BY startedAtMs, id")
    abstract suspend fun allSessionIntervals(): List<SessionIntervalRecord>
    @Upsert abstract suspend fun saveSessionInterval(interval: SessionIntervalRecord)
    @Query("DELETE FROM session_intervals") protected abstract suspend fun clearSessionIntervals()

    @Query("SELECT * FROM available_time_entries ORDER BY date DESC, createdAtMs DESC, id")
    abstract fun observeAvailableTimeEntries(): Flow<List<AvailableTimeEntryRecord>>
    @Query("SELECT * FROM available_time_entries ORDER BY date DESC, createdAtMs DESC, id")
    abstract suspend fun availableTimeEntries(): List<AvailableTimeEntryRecord>
    @Query("SELECT * FROM available_time_entries WHERE date = :date ORDER BY createdAtMs, id")
    abstract suspend fun availableTimeEntriesForDate(date: String): List<AvailableTimeEntryRecord>
    @Upsert abstract suspend fun saveAvailableTimeEntry(entry: AvailableTimeEntryRecord)
    @Query("DELETE FROM available_time_entries WHERE id = :id")
    abstract suspend fun deleteAvailableTimeEntry(id: String)
    @Query("DELETE FROM available_time_entries") protected abstract suspend fun clearAvailableTimeEntries()

    @Query("SELECT * FROM google_task_lists ORDER BY title COLLATE NOCASE, externalListId")
    abstract fun observeGoogleTaskLists(): Flow<List<GoogleTaskListRecord>>
    @Query("SELECT * FROM google_task_lists ORDER BY title COLLATE NOCASE, externalListId")
    abstract suspend fun googleTaskLists(): List<GoogleTaskListRecord>
    @Upsert abstract suspend fun saveGoogleTaskList(list: GoogleTaskListRecord)
    @Upsert abstract suspend fun saveGoogleTaskLists(lists: List<GoogleTaskListRecord>)
    @Query("DELETE FROM google_task_lists") protected abstract suspend fun clearGoogleTaskLists()
    @Query("DELETE FROM google_task_lists WHERE externalListId NOT IN (:keep)") protected abstract suspend fun deleteGoogleTaskListsNotIn(keep: List<String>)
    /** Drops cached list rows outside [keep]. Task rows are kept so local session history stays intact. */
    open suspend fun pruneGoogleTaskLists(keep: List<String>) { if (keep.isEmpty()) clearGoogleTaskLists() else deleteGoogleTaskListsNotIn(keep) }

    @Query("SELECT * FROM sync_state WHERE provider = :provider LIMIT 1")
    abstract fun observeSyncState(provider: String): Flow<SyncStateRecord?>
    @Query("SELECT * FROM sync_state ORDER BY provider")
    abstract suspend fun syncStates(): List<SyncStateRecord>
    @Query("SELECT * FROM sync_state WHERE provider = :provider LIMIT 1")
    abstract suspend fun syncState(provider: String): SyncStateRecord?
    @Upsert abstract suspend fun saveSyncState(state: SyncStateRecord)
    @Query("DELETE FROM sync_state") protected abstract suspend fun clearSyncStates()

    @Query("SELECT * FROM experiment_config ORDER BY createdAtMs, id")
    abstract fun observeExperimentConfig(): Flow<List<ExperimentConfigRecord>>
    @Query("SELECT * FROM experiment_config ORDER BY createdAtMs, id")
    abstract suspend fun experimentConfigs(): List<ExperimentConfigRecord>
    @Upsert abstract suspend fun saveExperimentConfig(config: ExperimentConfigRecord)
    @Query("DELETE FROM experiment_config") protected abstract suspend fun clearExperimentConfigs()

    @Query("SELECT * FROM daily_checkins ORDER BY date DESC")
    abstract fun observeDailyCheckins(): Flow<List<DailyCheckinRecord>>
    @Query("SELECT * FROM daily_checkins ORDER BY date DESC")
    abstract suspend fun dailyCheckins(): List<DailyCheckinRecord>
    @Query("SELECT * FROM daily_checkins WHERE date = :date LIMIT 1")
    abstract suspend fun dailyCheckin(date: String): DailyCheckinRecord?
    @Upsert abstract suspend fun saveDailyCheckin(checkin: DailyCheckinRecord)
    @Query("DELETE FROM daily_checkins WHERE date = :date")
    abstract suspend fun deleteDailyCheckin(date: String)
    @Query("DELETE FROM daily_checkins") protected abstract suspend fun clearDailyCheckins()

    @Query("SELECT * FROM reading_goals ORDER BY archived, createdAtMs, id")
    abstract fun observeReadingGoals(): Flow<List<ReadingGoalRecord>>
    @Query("SELECT * FROM reading_goals ORDER BY createdAtMs, id")
    abstract suspend fun readingGoals(): List<ReadingGoalRecord>
    @Query("SELECT * FROM reading_goals WHERE id = :id LIMIT 1")
    abstract suspend fun readingGoal(id: String): ReadingGoalRecord?
    @Upsert abstract suspend fun saveReadingGoal(goal: ReadingGoalRecord)
    @Query("DELETE FROM reading_goals WHERE id = :id")
    abstract suspend fun deleteReadingGoal(id: String)
    @Query("DELETE FROM reading_goals") protected abstract suspend fun clearReadingGoals()

    @Query("SELECT * FROM reading_logs ORDER BY date, id")
    abstract fun observeReadingLogs(): Flow<List<ReadingLogRecord>>
    @Query("SELECT * FROM reading_logs ORDER BY date, id")
    abstract suspend fun readingLogs(): List<ReadingLogRecord>
    @Query("SELECT * FROM reading_logs WHERE goalId = :goalId AND date = :date LIMIT 1")
    abstract suspend fun readingLog(goalId: String, date: String): ReadingLogRecord?
    @Upsert abstract suspend fun saveReadingLog(log: ReadingLogRecord)
    @Query("DELETE FROM reading_logs WHERE goalId = :goalId AND date = :date")
    abstract suspend fun deleteReadingLog(goalId: String, date: String)
    @Query("DELETE FROM reading_logs") protected abstract suspend fun clearReadingLogs()

    @Transaction
    open suspend fun snapshot(): Snapshot = Snapshot(
        version = CURRENT_BACKUP_VERSION,
        categories = categories(),
        tasks = tasks(),
        completions = completions(),
        sessions = sessions(),
        preferences = preferences(),
        nextSteps = nextSteps(),
        outcomes = outcomes(),
        milestones = milestones(),
        workRecords = workRecords(),
        recallPrompts = recallPrompts(),
        recallAttempts = recallAttempts(),
        sessionIntervals = allSessionIntervals(),
        availableTimeEntries = availableTimeEntries(),
        googleTaskLists = googleTaskLists(),
        syncStates = syncStates(),
        experimentConfigs = experimentConfigs(),
        dailyCheckins = dailyCheckins(),
        readingGoals = readingGoals(),
        readingLogs = readingLogs(),
    )

    @Query("UPDATE usage_sources SET generation=generation+1, revision=revision+1, frontierJson=NULL")
    protected abstract suspend fun invalidateUsageCollectors()

    @Transaction
    open suspend fun restore(snapshot: Snapshot) {
        BackupCodec.validate(snapshot)
        invalidateUsageCollectors()
        clearReadingLogs(); clearReadingGoals(); clearDailyCheckins(); clearExperimentConfigs(); clearSyncStates(); clearGoogleTaskLists(); clearAvailableTimeEntries()
        clearRecallAttempts(); clearRecallPrompts(); clearWorkRecords(); clearMilestones(); clearOutcomes()
        clearNextSteps(); clearSessionIntervals(); clearSessions(); clearPreferences(); clearCompletions(); clearTasks(); clearCategories()
        snapshot.categories.forEach { saveCategory(it) }
        snapshot.tasks.forEach { saveTask(it) }
        snapshot.completions.forEach { complete(it) }
        snapshot.sessions.forEach { saveSession(it) }
        snapshot.sessionIntervals.forEach { saveSessionInterval(it) }
        snapshot.preferences.forEach { savePreferences(it) }
        snapshot.nextSteps.forEach { saveNextStep(it) }
        snapshot.outcomes.forEach { saveOutcome(it) }
        snapshot.milestones.forEach { saveMilestone(it) }
        snapshot.workRecords.forEach { saveWork(it) }
        snapshot.recallPrompts.forEach { saveRecallPrompt(it) }
        snapshot.recallAttempts.forEach { saveRecallAttempt(it) }
        snapshot.availableTimeEntries.forEach { saveAvailableTimeEntry(it) }
        snapshot.googleTaskLists.forEach { saveGoogleTaskList(it) }
        snapshot.syncStates.forEach { saveSyncState(it) }
        snapshot.experimentConfigs.forEach { saveExperimentConfig(it) }
        snapshot.dailyCheckins.forEach { saveDailyCheckin(it) }
        snapshot.readingGoals.forEach { saveReadingGoal(it) }
        snapshot.readingLogs.forEach { saveReadingLog(it) }
    }

    @Transaction
    open suspend fun clearAllCoreAndV11Tables() {
        invalidateUsageCollectors()
        clearReadingLogs(); clearReadingGoals(); clearDailyCheckins(); clearExperimentConfigs(); clearSyncStates(); clearGoogleTaskLists(); clearAvailableTimeEntries()
        clearRecallAttempts(); clearRecallPrompts(); clearWorkRecords(); clearMilestones(); clearOutcomes()
        clearNextSteps(); clearSessionIntervals(); clearSessions(); clearPreferences(); clearCompletions(); clearTasks(); clearCategories()
    }
}

class EmberTypeConverters {
    @TypeConverter
    fun fromTimingMode(value: TimingMode): String = value.name

    @TypeConverter
    fun toTimingMode(value: String): TimingMode = when (value) {
        "FLEXIBLE", "COUNTDOWN" -> TimingMode.COUNTDOWN
        "OPEN_STOPWATCH" -> TimingMode.OPEN_STOPWATCH
        "MANUAL_LOG" -> TimingMode.MANUAL_LOG
        else -> throw IllegalArgumentException("Unknown TimingMode: $value")
    }
}

@Database(
    entities = [
        CategoryRecord::class,
        TaskRecord::class,
        CompletionRecord::class,
        SessionRecord::class,
        TaskPreferencesRecord::class,
        NextStepRecord::class,
        OutcomeRecord::class,
        MilestoneRecord::class,
        WorkRecord::class,
        RecallPromptRecord::class,
        RecallAttemptRecord::class,
        UsageSourceRecord::class,
        UsageWindowRecord::class,
        UsageIntervalRecord::class,
        SessionIntervalRecord::class,
        AvailableTimeEntryRecord::class,
        GoogleTaskListRecord::class,
        SyncStateRecord::class,
        ExperimentConfigRecord::class,
        DailyCheckinRecord::class,
        ReadingGoalRecord::class,
        ReadingLogRecord::class,
    ],
    version = 7,
    exportSchema = true,
)
@TypeConverters(EmberTypeConverters::class)
abstract class EmberDatabase : RoomDatabase() { abstract fun dao(): EmberDao; abstract fun usageDao(): UsageDao }

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS sessions (
            id TEXT NOT NULL PRIMARY KEY, taskId TEXT NOT NULL, status TEXT NOT NULL, kind TEXT NOT NULL,
            durationMs INTEGER NOT NULL, remainingMs INTEGER NOT NULL, startedAtMs INTEGER NOT NULL,
            segmentElapsedMs INTEGER, bootCount INTEGER NOT NULL, deadlineWallMs INTEGER, endedAtMs INTEGER,
            title TEXT NOT NULL, note TEXT NOT NULL, generation TEXT NOT NULL, activeSlot INTEGER,
            reviewed INTEGER NOT NULL, alertClaimed INTEGER NOT NULL,
            FOREIGN KEY(taskId) REFERENCES tasks(id) ON UPDATE NO ACTION ON DELETE CASCADE)""")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_sessions_taskId ON sessions(taskId)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_sessions_activeSlot ON sessions(activeSlot)")
        db.execSQL("""CREATE TABLE IF NOT EXISTS task_preferences (
            taskId TEXT NOT NULL PRIMARY KEY, focusMinutes INTEGER NOT NULL, reminderMinuteOfDay INTEGER,
            reminderEnabled INTEGER NOT NULL, revision TEXT NOT NULL, nextReminderAtMs INTEGER,
            followUpAtMs INTEGER, deliveryDate TEXT, deliveredCount INTEGER NOT NULL, suppressedDate TEXT,
            FOREIGN KEY(taskId) REFERENCES tasks(id) ON UPDATE NO ACTION ON DELETE CASCADE)""")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS next_steps (
            id TEXT NOT NULL PRIMARY KEY, taskId TEXT NOT NULL, text TEXT NOT NULL,
            createdAtMs INTEGER NOT NULL, closedAtMs INTEGER, completed INTEGER NOT NULL,
            activeSlot INTEGER,
            FOREIGN KEY(taskId) REFERENCES tasks(id) ON UPDATE NO ACTION ON DELETE CASCADE)""")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_next_steps_taskId ON next_steps(taskId)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_next_steps_taskId_activeSlot ON next_steps(taskId, activeSlot)")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS outcomes (id TEXT NOT NULL PRIMARY KEY, taskId TEXT NOT NULL, title TEXT NOT NULL, activeSlot INTEGER, completed INTEGER NOT NULL, archived INTEGER NOT NULL, FOREIGN KEY(taskId) REFERENCES tasks(id) ON UPDATE NO ACTION ON DELETE CASCADE)""")
        db.execSQL("CREATE UNIQUE INDEX index_outcomes_taskId_activeSlot ON outcomes(taskId, activeSlot)")
        db.execSQL("""CREATE TABLE IF NOT EXISTS milestones (id TEXT NOT NULL PRIMARY KEY, outcomeId TEXT NOT NULL, title TEXT NOT NULL, finishCondition TEXT NOT NULL, position INTEGER NOT NULL, completed INTEGER NOT NULL, currentSlot INTEGER, archived INTEGER NOT NULL, FOREIGN KEY(outcomeId) REFERENCES outcomes(id) ON UPDATE NO ACTION ON DELETE CASCADE)""")
        db.execSQL("CREATE UNIQUE INDEX index_milestones_outcomeId_currentSlot ON milestones(outcomeId, currentSlot)")
        db.execSQL("""CREATE TABLE IF NOT EXISTS work_records (sessionId TEXT NOT NULL PRIMARY KEY, milestoneId TEXT, firstStep TEXT NOT NULL, expectedResult TEXT NOT NULL, blocker TEXT NOT NULL, independentWork TEXT NOT NULL, assistance TEXT NOT NULL, artifactUrl TEXT NOT NULL, sourceSessionId TEXT, savedAtMs INTEGER, revision TEXT NOT NULL, FOREIGN KEY(sessionId) REFERENCES sessions(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(milestoneId) REFERENCES milestones(id) ON UPDATE NO ACTION ON DELETE NO ACTION, FOREIGN KEY(sourceSessionId) REFERENCES sessions(id) ON UPDATE NO ACTION ON DELETE NO ACTION)""")
        db.execSQL("CREATE INDEX index_work_records_milestoneId ON work_records(milestoneId)")
        db.execSQL("CREATE INDEX index_work_records_sourceSessionId ON work_records(sourceSessionId)")
        db.execSQL("""CREATE TABLE IF NOT EXISTS recall_prompts (id TEXT NOT NULL PRIMARY KEY, sourceSessionId TEXT NOT NULL, question TEXT NOT NULL, reference TEXT NOT NULL, nextDate TEXT, archived INTEGER NOT NULL, revision TEXT NOT NULL, FOREIGN KEY(sourceSessionId) REFERENCES sessions(id) ON UPDATE NO ACTION ON DELETE CASCADE)""")
        db.execSQL("CREATE INDEX index_recall_prompts_sourceSessionId ON recall_prompts(sourceSessionId)")
        db.execSQL("""CREATE TABLE IF NOT EXISTS recall_attempts (id TEXT NOT NULL PRIMARY KEY, promptId TEXT NOT NULL, question TEXT NOT NULL, reference TEXT NOT NULL, answer TEXT NOT NULL, mental INTEGER NOT NULL, assessment TEXT NOT NULL, reviewedAtMs INTEGER NOT NULL, FOREIGN KEY(promptId) REFERENCES recall_prompts(id) ON UPDATE NO ACTION ON DELETE CASCADE)""")
        db.execSQL("CREATE INDEX index_recall_attempts_promptId ON recall_attempts(promptId)")
    }
}

val MIGRATION_4_5 = object : Migration(4,5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS usage_sources (deviceId TEXT NOT NULL PRIMARY KEY, displayName TEXT NOT NULL, kind TEXT NOT NULL, collectorId TEXT NOT NULL, metricId TEXT NOT NULL, localSlot INTEGER, generation INTEGER NOT NULL, revision INTEGER NOT NULL, collectionEpochId TEXT NOT NULL, enabled INTEGER NOT NULL, consentStartMs INTEGER NOT NULL, readFloorMs INTEGER NOT NULL, awaitingAccess INTEGER NOT NULL, hasObservedAccess INTEGER NOT NULL, retainedFromMs INTEGER NOT NULL, processedThroughMs INTEGER, frontierJson TEXT, lastSuccessfulReadAtMs INTEGER, lastCheckedAtMs INTEGER, lastBootCount INTEGER, lastWallMs INTEGER, lastElapsedMs INTEGER, lastProblem TEXT, provisionalFloorMs INTEGER NOT NULL, replayResetReason TEXT)""")
        db.execSQL("CREATE UNIQUE INDEX index_usage_sources_localSlot ON usage_sources(localSlot)")
        db.execSQL("""CREATE TABLE IF NOT EXISTS usage_windows (deviceId TEXT NOT NULL, collectionEpochId TEXT NOT NULL, windowStartMs INTEGER NOT NULL, effectiveStartMs INTEGER NOT NULL, effectiveEndMs INTEGER NOT NULL, capturedAtMs INTEGER NOT NULL, checkedAtMs INTEGER NOT NULL, sourceRevision INTEGER NOT NULL, generation INTEGER NOT NULL, algorithmVersion INTEGER NOT NULL, metadataJson TEXT NOT NULL, PRIMARY KEY(deviceId,collectionEpochId,windowStartMs), FOREIGN KEY(deviceId) REFERENCES usage_sources(deviceId) ON UPDATE NO ACTION ON DELETE CASCADE)""")
        db.execSQL("CREATE INDEX index_usage_windows_deviceId_effectiveStartMs ON usage_windows(deviceId,effectiveStartMs)")
        db.execSQL("""CREATE TABLE IF NOT EXISTS usage_intervals (deviceId TEXT NOT NULL, collectionEpochId TEXT NOT NULL, windowStartMs INTEGER NOT NULL, episodeId TEXT NOT NULL, startMs INTEGER NOT NULL, endMs INTEGER NOT NULL, packageName TEXT NOT NULL, provisional INTEGER NOT NULL, PRIMARY KEY(deviceId,collectionEpochId,windowStartMs,episodeId,startMs,endMs), FOREIGN KEY(deviceId,collectionEpochId,windowStartMs) REFERENCES usage_windows(deviceId,collectionEpochId,windowStartMs) ON UPDATE NO ACTION ON DELETE CASCADE)""")
        db.execSQL("CREATE INDEX index_usage_intervals_deviceId_collectionEpochId_windowStartMs ON usage_intervals(deviceId,collectionEpochId,windowStartMs)")
        db.execSQL("CREATE INDEX index_usage_intervals_deviceId_startMs ON usage_intervals(deviceId,startMs)")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tasks ADD COLUMN priority INTEGER NOT NULL DEFAULT 2")
        db.execSQL("ALTER TABLE tasks ADD COLUMN dueDate TEXT")
        db.execSQL("ALTER TABLE tasks ADD COLUMN sourceProvider TEXT NOT NULL DEFAULT 'LOCAL'")
        db.execSQL("ALTER TABLE tasks ADD COLUMN externalTaskId TEXT")
        db.execSQL("ALTER TABLE tasks ADD COLUMN externalListId TEXT")
        db.execSQL("ALTER TABLE tasks ADD COLUMN externalEtag TEXT")
        db.execSQL("ALTER TABLE tasks ADD COLUMN externalUpdatedAtMs INTEGER")
        db.execSQL("ALTER TABLE tasks ADD COLUMN externalDeleted INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE tasks ADD COLUMN externalHidden INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE tasks ADD COLUMN lastSyncedAtMs INTEGER")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_tasks_sourceProvider_externalTaskId ON tasks(sourceProvider, externalTaskId)")

        db.execSQL("ALTER TABLE sessions ADD COLUMN timingMode TEXT NOT NULL DEFAULT 'COUNTDOWN'")
        db.execSQL("ALTER TABLE sessions ADD COLUMN activeDurationMs INTEGER")
        db.execSQL("ALTER TABLE sessions ADD COLUMN breakDurationMs INTEGER")
        db.execSQL("ALTER TABLE sessions ADD COLUMN interruptionCount INTEGER")
        db.execSQL("ALTER TABLE sessions ADD COLUMN expectedDurationMs INTEGER")
        db.execSQL("ALTER TABLE sessions ADD COLUMN difficultyRating INTEGER")
        db.execSQL("ALTER TABLE sessions ADD COLUMN focusRating INTEGER")
        db.execSQL("ALTER TABLE sessions ADD COLUMN startingEnergy INTEGER")
        db.execSQL("ALTER TABLE sessions ADD COLUMN endingEnergy INTEGER")
        db.execSQL("ALTER TABLE sessions ADD COLUMN outcome TEXT")
        db.execSQL("ALTER TABLE sessions ADD COLUMN hybridGoalTag TEXT")
        db.execSQL(
            """
            UPDATE sessions
            SET activeDurationMs = MAX(0, durationMs - remainingMs)
            WHERE status IN ('FINISHED', 'CANCELLED', 'INTERRUPTED')
            """.trimIndent(),
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS session_intervals (
                id TEXT NOT NULL PRIMARY KEY,
                sessionId TEXT NOT NULL,
                kind TEXT NOT NULL,
                startedAtMs INTEGER NOT NULL,
                endedAtMs INTEGER,
                note TEXT,
                FOREIGN KEY(sessionId) REFERENCES sessions(id) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_session_intervals_sessionId_startedAtMs ON session_intervals(sessionId, startedAtMs)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS available_time_entries (
                id TEXT NOT NULL PRIMARY KEY,
                date TEXT NOT NULL,
                windowStartMs INTEGER,
                windowEndMs INTEGER,
                availableMinutes INTEGER NOT NULL,
                note TEXT,
                createdAtMs INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_available_time_entries_date ON available_time_entries(date)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS google_task_lists (
                externalListId TEXT NOT NULL PRIMARY KEY,
                title TEXT NOT NULL,
                etag TEXT,
                updatedAtMs INTEGER,
                lastSyncedAtMs INTEGER NOT NULL
            )
            """.trimIndent(),
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS sync_state (
                provider TEXT NOT NULL PRIMARY KEY,
                cursorUpdatedMin TEXT,
                lastSyncAtMs INTEGER,
                lastStatus TEXT NOT NULL,
                lastError TEXT
            )
            """.trimIndent(),
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS experiment_config (
                id TEXT NOT NULL PRIMARY KEY,
                startDate TEXT NOT NULL,
                primaryDays INTEGER NOT NULL DEFAULT 30,
                plannedEndDate TEXT NOT NULL,
                extensionCount INTEGER NOT NULL DEFAULT 0,
                extensionReason TEXT,
                status TEXT NOT NULL DEFAULT 'ACTIVE',
                stopReason TEXT,
                hardwareMode TEXT NOT NULL DEFAULT 'STANDARD',
                createdAtMs INTEGER NOT NULL,
                updatedAtMs INTEGER NOT NULL
            )
            """.trimIndent(),
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS daily_checkins (
                date TEXT NOT NULL PRIMARY KEY,
                status TEXT NOT NULL,
                note TEXT,
                recordedAtMs INTEGER NOT NULL,
                updatedAtMs INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }
}

/** v7: reading goals and per-day page logs. Additive only; no existing row changes. */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS reading_goals (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, author TEXT, totalPages INTEGER NOT NULL, startPage INTEGER NOT NULL, startDate TEXT NOT NULL, targetDate TEXT NOT NULL, createdAtMs INTEGER NOT NULL, finishedAtMs INTEGER, archived INTEGER NOT NULL)""")
        db.execSQL("""CREATE TABLE IF NOT EXISTS reading_logs (id TEXT NOT NULL PRIMARY KEY, goalId TEXT NOT NULL, date TEXT NOT NULL, page INTEGER NOT NULL, loggedAtMs INTEGER NOT NULL, FOREIGN KEY(goalId) REFERENCES reading_goals(id) ON UPDATE NO ACTION ON DELETE CASCADE)""")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_reading_logs_goalId_date ON reading_logs(goalId, date)")
    }
}
