package dev.toghrul.ember.data

import dev.toghrul.ember.domain.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

const val CURRENT_BACKUP_VERSION = 6

@Serializable
data class Snapshot(
    val version: Int = CURRENT_BACKUP_VERSION,
    val categories: List<CategoryRecord> = emptyList(),
    val tasks: List<TaskRecord> = emptyList(),
    val completions: List<CompletionRecord> = emptyList(),
    val sessions: List<SessionRecord> = emptyList(),
    val preferences: List<TaskPreferencesRecord> = emptyList(),
    val nextSteps: List<NextStepRecord> = emptyList(),
    val outcomes: List<OutcomeRecord> = emptyList(),
    val milestones: List<MilestoneRecord> = emptyList(),
    val workRecords: List<WorkRecord> = emptyList(),
    val recallPrompts: List<RecallPromptRecord> = emptyList(),
    val recallAttempts: List<RecallAttemptRecord> = emptyList(),
    val sessionIntervals: List<SessionIntervalRecord> = emptyList(),
    val availableTimeEntries: List<AvailableTimeEntryRecord> = emptyList(),
    val googleTaskLists: List<GoogleTaskListRecord> = emptyList(),
    val syncStates: List<SyncStateRecord> = emptyList(),
    val experimentConfigs: List<ExperimentConfigRecord> = emptyList(),
    val dailyCheckins: List<DailyCheckinRecord> = emptyList(),
    val readingGoals: List<ReadingGoalRecord> = emptyList(),
    val readingLogs: List<ReadingLogRecord> = emptyList(),
)

object BackupCodec {
    const val MAX_BYTES = 8 * 1024 * 1024
    private val json = Json { prettyPrint = true; encodeDefaults = true }
    private val secretPatterns = listOf(
        "accesstoken",
        "refreshtoken",
        "clientsecret",
        "idtoken",
        "access_token",
        "refresh_token",
        "client_secret",
        "id_token",
        "bearer ",
        "ya29.",
    )

    private fun parseIsoDate(raw: String, message: String): LocalDate = try {
        LocalDate.parse(raw).also { require(it.toString() == raw) { message } }
    } catch (_: java.time.DateTimeException) {
        throw IllegalArgumentException(message)
    }

    private fun containsSecretPattern(value: String?): Boolean {
        if (value == null) return false
        val lower = value.lowercase(Locale.ROOT)
        return secretPatterns.any { it in lower }
    }

    fun encode(snapshot: Snapshot): String = json.encodeToString(snapshot)
    fun decode(text: String): Snapshot {
        require(text.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) { "Backup exceeds the 8 MB limit." }
        val snapshot = try {
            val document = json.parseToJsonElement(text)
            require(document is JsonObject && document.keys.containsAll(listOf("version", "categories", "tasks", "completions"))) {
                "This file is not a complete Ember backup."
            }
            val version = document["version"]?.toString()?.toIntOrNull()
            require(version in 1..CURRENT_BACKUP_VERSION) { "This backup version is not supported." }
            require(version == 1 || document.keys.containsAll(listOf("sessions", "preferences"))) { "This backup is incomplete." }
            require(version!! < 3 || "nextSteps" in document) { "This v3 backup is incomplete." }
            require(version < 4 || document.keys.containsAll(listOf("outcomes", "milestones", "workRecords", "recallPrompts", "recallAttempts"))) { "This v4 backup is incomplete." }
            require(version < 5 || document.keys.containsAll(listOf("sessionIntervals", "availableTimeEntries", "googleTaskLists", "syncStates", "experimentConfigs", "dailyCheckins"))) { "This v5 backup is incomplete." }
            require(version < 6 || document.keys.containsAll(listOf("readingGoals", "readingLogs"))) { "This v6 backup is incomplete." }
            json.decodeFromString<Snapshot>(text)
        }
        catch (_: SerializationException) { throw IllegalArgumentException("This is not a valid Ember backup.") }
        validate(snapshot)
        return snapshot
    }

    fun validate(s: Snapshot) {
        validateGrowth(s)
        require(s.version in 1..CURRENT_BACKUP_VERSION) { "This backup version is not supported." }
        require(s.version >= 3 || s.nextSteps.isEmpty()) { "Next steps require a v3 backup." }
        require(
            s.version >= 5 || (
                s.sessionIntervals.isEmpty() &&
                    s.availableTimeEntries.isEmpty() &&
                    s.googleTaskLists.isEmpty() &&
                    s.syncStates.isEmpty() &&
                    s.experimentConfigs.isEmpty() &&
                    s.dailyCheckins.isEmpty()
                ),
        ) { "V1.1 collections require a v5 backup." }
        require(s.version >= 6 || (s.readingGoals.isEmpty() && s.readingLogs.isEmpty())) { "Reading goals require a v6 backup." }
        require(s.tasks.size <= 10000 && s.categories.size <= 1000 && s.completions.size <= 200000) { "This backup contains too many records." }
        fun validIds(ids: List<String>) = ids.all { it.isNotBlank() && it.length <= 128 } && ids.toSet().size == ids.size
        require(validIds(s.categories.map { it.id }) && validIds(s.tasks.map { it.id })) { "Backup has missing or duplicate IDs." }
        require(s.categories.all { it.name.trim().length in 1..40 }) { "Category names must contain 1–40 characters." }
        require(s.categories.map { it.name.trim().lowercase(Locale.ROOT) }.toSet().size == s.categories.size) { "Backup has duplicate category names." }
        val categoryIds = s.categories.map { it.id }.toSet()
        val taskIds = s.tasks.map { it.id }.toSet()
        require(s.nextSteps.size <= 100000 && validIds(s.nextSteps.map { it.id })) { "Backup has invalid or too many next steps." }
        require(s.nextSteps.filter { it.activeSlot != null }.map { it.taskId }.let { it.size == it.toSet().size }) { "A task has more than one current next step." }
        s.nextSteps.forEach {
            require(it.taskId in taskIds) { "A next step refers to a missing task." }
            require(it.text.isNotBlank() && it.text.length <= MAX_NEXT_STEP_LENGTH) { "Next steps must contain 1–300 characters." }
            require(it.createdAtMs >= 0 && (it.closedAtMs == null || it.closedAtMs >= 0)) { "Next step has an invalid timestamp." }
            require(if (it.closedAtMs == null) it.activeSlot == 1 && !it.completed else it.activeSlot == null) { "Next step has an invalid active state." }
        }
        s.tasks.forEach {
            validateTaskFields(it.name, it.description, it.icon, it.accent)
            require(it.createdAt >= 0) { "Backup contains an invalid creation date." }
            require(it.categoryId == null || it.categoryId in categoryIds) { "A task refers to a missing category." }
            require(it.priority in TaskPriority.LOW.value..TaskPriority.URGENT.value) { "Task priority is invalid." }
            it.dueDate?.let { d -> parseIsoDate(d, "Task due date is invalid.") }
            when (it.sourceProvider) {
                TaskSourceProvider.LOCAL -> require(it.externalTaskId == null) { "Local tasks cannot carry an external task ID." }
                TaskSourceProvider.GOOGLE_TASKS -> require(!it.externalTaskId.isNullOrBlank() && it.externalTaskId.length <= 256) { "Google Tasks entry is missing an external task ID." }
            }
            require(it.externalListId == null || it.externalListId.length <= 256) { "Task external list ID is too long." }
            require(it.externalEtag == null || it.externalEtag.length <= 256) { "Task external etag is too long." }
            require(it.externalUpdatedAtMs == null || it.externalUpdatedAtMs >= 0L) { "Task external updated timestamp is invalid." }
            require(it.lastSyncedAtMs == null || it.lastSyncedAtMs >= 0L) { "Task sync timestamp is invalid." }
            if (s.version < 5) {
                require(
                    it.priority == TaskPriority.MEDIUM.value &&
                        it.dueDate == null &&
                        it.sourceProvider == TaskSourceProvider.LOCAL &&
                        it.externalTaskId == null &&
                        it.externalListId == null &&
                        it.externalEtag == null &&
                        it.externalUpdatedAtMs == null &&
                        !it.externalDeleted &&
                        !it.externalHidden &&
                        it.lastSyncedAtMs == null,
                ) { "V1.1 task fields require a v5 backup." }
            }
        }
        val externalTaskKeys = s.tasks.mapNotNull { t -> t.externalTaskId?.let { ext -> t.sourceProvider to ext } }
        require(externalTaskKeys.size == externalTaskKeys.toSet().size) { "Backup contains duplicate external task IDs." }
        require(s.completions.map { it.taskId to it.date }.toSet().size == s.completions.size) { "Backup contains duplicate completion days." }
        require(s.sessions.size <= 100000 && s.preferences.size <= s.tasks.size) { "This backup contains too many session records." }
        require(validIds(s.sessions.map { it.id }) && validIds(s.preferences.map { it.taskId })) { "Backup has missing or duplicate session IDs." }
        require(s.sessions.count { it.activeSlot != null } <= 1) { "Backup contains more than one active timer." }
        val sessionIds = s.sessions.map { it.id }.toSet()
        s.sessions.forEach {
            require(it.taskId in taskIds && it.generation.isNotBlank() && it.generation.length <= 128) { "Session refers to a missing task or invalid timer." }
            if (s.version < 5) {
                require(it.durationMs in 60000L..10800000L && it.remainingMs in 0..it.durationMs) { "Session has an invalid duration." }
                require(it.kind != SessionKind.BREAK || it.durationMs == BREAK_DURATION_MS) { "Break has an invalid duration." }
                require(
                    it.timingMode == TimingMode.COUNTDOWN &&
                        it.activeDurationMs == null &&
                        it.breakDurationMs == null &&
                        it.interruptionCount == null &&
                        it.expectedDurationMs == null &&
                        it.difficultyRating == null &&
                        it.focusRating == null &&
                        it.startingEnergy == null &&
                        it.endingEnergy == null &&
                        it.outcome == null &&
                        it.hybridGoalTag == null,
                ) { "V1.1 session fields require a v5 backup." }
            } else {
                when (it.timingMode) {
                    TimingMode.COUNTDOWN -> require(it.durationMs > 0L && it.remainingMs in 0L..it.durationMs) { "Session has an invalid duration." }
                    TimingMode.OPEN_STOPWATCH -> require(it.durationMs >= 0L && it.remainingMs >= 0L) { "Stopwatch session has an invalid duration." }
                    TimingMode.MANUAL_LOG -> require(
                        it.durationMs > 0L &&
                            it.remainingMs == 0L &&
                            it.status == SessionStatus.FINISHED &&
                            it.activeSlot == null,
                    ) { "Manual log session must be finished with no active timer." }
                }
                require(it.activeDurationMs == null || it.activeDurationMs >= 0L) { "Session active duration is invalid." }
                require(it.breakDurationMs == null || it.breakDurationMs >= 0L) { "Session break duration is invalid." }
                require(it.interruptionCount == null || it.interruptionCount >= 0) { "Session interruption count is invalid." }
                require(it.expectedDurationMs == null || it.expectedDurationMs > 0L) { "Session expected duration is invalid." }
                listOfNotNull(it.difficultyRating, it.focusRating, it.startingEnergy, it.endingEnergy).forEach { rating ->
                    require(rating in 1..5) { "Session ratings must be between 1 and 5." }
                }
            }
            require(it.startedAtMs >= 0 && (it.endedAtMs == null || it.endedAtMs >= 0)) { "Session has an invalid timestamp." }
            require(it.title.length <= 120 && it.note.length <= 2000) { "Session title or note is too long." }
            val active = it.status == SessionStatus.RUNNING || it.status == SessionStatus.PAUSED
            require(if (active) it.activeSlot == 1 && it.endedAtMs == null else it.activeSlot == null) { "Session has invalid active state." }
            require(it.status != SessionStatus.FINISHED || it.remainingMs == 0L) { "Finished session still has time remaining." }
        }
        s.preferences.forEach {
            require(it.taskId in taskIds) { "Preferences refer to a missing task." }
            if (s.version < 5) {
                require(it.focusMinutes in 1..180) { "Choose a duration from 1 to 180 minutes." }
            } else {
                require(it.focusMinutes >= 1) { "Focus duration must be at least 1 minute." }
            }
            require(it.reminderMinuteOfDay == null || it.reminderMinuteOfDay in 0..1439) { "Reminder time is invalid." }
            require(!it.reminderEnabled || it.reminderMinuteOfDay != null) { "Enabled reminder has no time." }
            require(it.deliveredCount in 0..2 && it.revision.isNotBlank() && it.revision.length <= 128) { "Reminder state is invalid." }
            listOfNotNull(it.suppressedDate, it.deliveryDate).forEach { date ->
                parseIsoDate(date, "Invalid reminder date.")
            }
        }
        s.completions.forEach {
            require(it.taskId in taskIds) { "A completion refers to a missing task." }
            require(it.note.length <= 2000) { "A completion note exceeds 2,000 characters." }
            try {
                val date = LocalDate.parse(it.date)
                val zone = ZoneId.of(it.zone)
                require(date.toString() == it.date && date <= LocalDate.now(zone)) { "Backup contains an invalid or future completion date." }
            } catch (_: java.time.DateTimeException) {
                throw IllegalArgumentException("Backup contains an invalid date or time zone.")
            }
        }
        require(s.sessionIntervals.size <= 100000 && validIds(s.sessionIntervals.map { it.id })) { "Backup has invalid or duplicate session interval IDs." }
        s.sessionIntervals.forEach {
            require(it.sessionId in sessionIds) { "Session interval refers to a missing session." }
            require(it.startedAtMs >= 0L && (it.endedAtMs == null || it.endedAtMs >= it.startedAtMs)) { "Session interval has an invalid timestamp." }
            require(it.note == null || it.note.length <= 1000) { "Session interval note is too long." }
        }
        require(s.availableTimeEntries.size <= 100000 && validIds(s.availableTimeEntries.map { it.id })) { "Backup has invalid or duplicate available time entry IDs." }
        s.availableTimeEntries.forEach {
            parseIsoDate(it.date, "Available time entry has an invalid date.")
            require(it.availableMinutes > 0) { "Available time must be positive." }
            require(
                (it.windowStartMs == null && it.windowEndMs == null) ||
                    (it.windowStartMs != null && it.windowEndMs != null && it.windowStartMs >= 0L && it.windowEndMs > it.windowStartMs),
            ) { "Available time window bounds are invalid." }
            require(it.createdAtMs >= 0L) { "Available time entry has an invalid timestamp." }
            require(it.note == null || it.note.length <= 1000) { "Available time note is too long." }
        }
        require(s.googleTaskLists.size <= 1000 && validIds(s.googleTaskLists.map { it.externalListId })) { "Backup has invalid or duplicate Google task list IDs." }
        s.googleTaskLists.forEach {
            require(it.title.isNotBlank() && it.title.length <= 256) { "Google task list title is invalid." }
            require(it.etag == null || it.etag.length <= 256) { "Google task list etag is too long." }
            require(it.updatedAtMs == null || it.updatedAtMs >= 0L) { "Google task list updated timestamp is invalid." }
            require(it.lastSyncedAtMs >= 0L) { "Google task list sync timestamp is invalid." }
        }
        require(s.syncStates.size <= 100 && validIds(s.syncStates.map { it.provider })) { "Backup has invalid or duplicate sync state providers." }
        s.syncStates.forEach {
            require(it.lastSyncAtMs == null || it.lastSyncAtMs >= 0L) { "Sync state timestamp is invalid." }
            require(it.lastStatus.isNotBlank() && it.lastStatus.length <= 64) { "Sync state status is invalid." }
            require(it.lastError == null || it.lastError.length <= 1000) { "Sync state error message is too long." }
            require(
                !containsSecretPattern(it.cursorUpdatedMin) &&
                    !containsSecretPattern(it.lastStatus) &&
                    !containsSecretPattern(it.lastError),
            ) { "Backup sync state cannot contain OAuth credentials or tokens." }
        }
        require(s.experimentConfigs.size <= 100 && validIds(s.experimentConfigs.map { it.id })) { "Backup has invalid or duplicate experiment config IDs." }
        s.experimentConfigs.forEach {
            val start = parseIsoDate(it.startDate, "Experiment start date is invalid.")
            val plannedEnd = parseIsoDate(it.plannedEndDate, "Experiment planned end date is invalid.")
            require(!plannedEnd.isBefore(start)) { "Experiment planned end date cannot precede start date." }
            require(it.primaryDays > 0 && it.extensionCount >= 0) { "Experiment horizon values are invalid." }
            require(it.extensionReason == null || it.extensionReason.length <= 1000) { "Experiment extension reason is too long." }
            require(it.stopReason == null || it.stopReason.length <= 1000) { "Experiment stop reason is too long." }
            require(it.createdAtMs >= 0L && it.updatedAtMs >= it.createdAtMs) { "Experiment config timestamps are invalid." }
        }
        require(s.dailyCheckins.size <= 10000 && validIds(s.dailyCheckins.map { it.date })) { "Backup has duplicate or invalid daily check-in dates." }
        s.dailyCheckins.forEach {
            parseIsoDate(it.date, "Daily check-in date is invalid.")
            require(it.note == null || it.note.length <= 1000) { "Daily check-in note is too long." }
            require(it.recordedAtMs >= 0L && it.updatedAtMs >= it.recordedAtMs) { "Daily check-in timestamps are invalid." }
        }
        require(s.readingGoals.size <= 10000 && validIds(s.readingGoals.map { it.id })) { "Backup has invalid or duplicate reading goal IDs." }
        val goals = s.readingGoals.associateBy { it.id }
        s.readingGoals.forEach {
            validateReadingGoal(it.title, it.totalPages, it.startPage,
                parseIsoDate(it.startDate, "Reading goal start date is invalid."), parseIsoDate(it.targetDate, "Reading goal target date is invalid."))
            require(it.author == null || it.author.length <= MAX_BOOK_TITLE) { "Reading goal author is too long." }
            require(it.createdAtMs >= 0L && (it.finishedAtMs == null || it.finishedAtMs >= 0L)) { "Reading goal timestamps are invalid." }
        }
        require(s.readingLogs.size <= 200000 && validIds(s.readingLogs.map { it.id })) { "Backup has invalid or duplicate reading log IDs." }
        require(s.readingLogs.map { it.goalId to it.date }.toSet().size == s.readingLogs.size) { "Backup has two reading logs for one book on one day." }
        s.readingLogs.forEach {
            val goal = goals[it.goalId] ?: throw IllegalArgumentException("A reading log refers to a missing book.")
            parseIsoDate(it.date, "Reading log date is invalid.")
            validateReadingPage(it.page, goal)
            require(it.loggedAtMs >= 0L) { "Reading log timestamp is invalid." }
        }
    }
}
