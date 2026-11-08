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

@Serializable
data class Snapshot(
    val version: Int = 4,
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
)

object BackupCodec {
    const val MAX_BYTES = 8 * 1024 * 1024
    private val json = Json { prettyPrint = true; encodeDefaults = true }
    fun encode(snapshot: Snapshot): String = json.encodeToString(snapshot)
    fun decode(text: String): Snapshot {
        require(text.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) { "Backup exceeds the 8 MB limit." }
        val snapshot = try {
            val document = json.parseToJsonElement(text)
            require(document is JsonObject && document.keys.containsAll(listOf("version", "categories", "tasks", "completions"))) {
                "This file is not a complete Ember backup."
            }
            val version = document["version"]?.toString()?.toIntOrNull()
            require(version in 1..4) { "This backup version is not supported." }
            require(version == 1 || document.keys.containsAll(listOf("sessions", "preferences"))) { "This backup is incomplete." }
            require(version!! < 3 || "nextSteps" in document) { "This v3 backup is incomplete." }
            require(version != 4 || document.keys.containsAll(listOf("outcomes", "milestones", "workRecords", "recallPrompts", "recallAttempts"))) { "This v4 backup is incomplete." }
            json.decodeFromString<Snapshot>(text)
        }
        catch (_: SerializationException) { throw IllegalArgumentException("This is not a valid Ember backup.") }
        validate(snapshot)
        return snapshot
    }

    fun validate(s: Snapshot) {
        validateGrowth(s)
        require(s.version in 1..4) { "This backup version is not supported." }
        require(s.version >= 3 || s.nextSteps.isEmpty()) { "Next steps require a v3 backup." }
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
        }
        require(s.completions.map { it.taskId to it.date }.toSet().size == s.completions.size) { "Backup contains duplicate completion days." }
        require(s.sessions.size <= 100000 && s.preferences.size <= s.tasks.size) { "This backup contains too many session records." }
        require(validIds(s.sessions.map { it.id }) && validIds(s.preferences.map { it.taskId })) { "Backup has missing or duplicate session IDs." }
        require(s.sessions.count { it.activeSlot != null } <= 1) { "Backup contains more than one active timer." }
        s.sessions.forEach {
            require(it.taskId in taskIds && it.generation.isNotBlank() && it.generation.length <= 128) { "Session refers to a missing task or invalid timer." }
            require(it.durationMs in 60000L..10800000L && it.remainingMs in 0..it.durationMs) { "Session has an invalid duration." }
            require(it.kind != SessionKind.BREAK || it.durationMs == BREAK_DURATION_MS) { "Break has an invalid duration." }
            require(it.startedAtMs >= 0 && (it.endedAtMs == null || it.endedAtMs >= 0)) { "Session has an invalid timestamp." }
            require(it.title.length <= 120 && it.note.length <= 2000) { "Session title or note is too long." }
            val active = it.status == SessionStatus.RUNNING || it.status == SessionStatus.PAUSED
            require(if (active) it.activeSlot == 1 && it.endedAtMs == null else it.activeSlot == null) { "Session has invalid active state." }
            require(it.status != SessionStatus.FINISHED || it.remainingMs == 0L) { "Finished session still has time remaining." }
        }
        s.preferences.forEach {
            require(it.taskId in taskIds) { "Preferences refer to a missing task." }
            validateFocusMinutes(it.focusMinutes)
            require(it.reminderMinuteOfDay == null || it.reminderMinuteOfDay in 0..1439) { "Reminder time is invalid." }
            require(!it.reminderEnabled || it.reminderMinuteOfDay != null) { "Enabled reminder has no time." }
            require(it.deliveredCount in 0..2 && it.revision.isNotBlank() && it.revision.length <= 128) { "Reminder state is invalid." }
            listOfNotNull(it.suppressedDate, it.deliveryDate).forEach { date ->
                try { require(LocalDate.parse(date).toString() == date) { "Invalid reminder date." } }
                catch (_: java.time.DateTimeException) { throw IllegalArgumentException("Invalid reminder date.") }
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
    }
}
