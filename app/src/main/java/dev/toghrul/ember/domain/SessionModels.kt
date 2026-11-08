package dev.toghrul.ember.domain

import androidx.room.*
import kotlinx.serialization.Serializable
import java.util.UUID

const val DEFAULT_FOCUS_MINUTES = 50
const val BREAK_DURATION_MS = 600_000L

data class ClockReading(val wallMs: Long, val elapsedMs: Long, val bootCount: Int)
@Serializable enum class SessionStatus { RUNNING, PAUSED, FINISHED, CANCELLED, INTERRUPTED }
@Serializable enum class SessionKind { FOCUS, BREAK }

@Serializable
@Entity(tableName = "sessions", indices = [Index("taskId"), Index(value = ["activeSlot"], unique = true)], foreignKeys = [
    ForeignKey(entity = TaskRecord::class, parentColumns = ["id"], childColumns = ["taskId"], onDelete = ForeignKey.CASCADE)
])
data class SessionRecord(
    @PrimaryKey val id: String,
    val taskId: String,
    val status: SessionStatus = SessionStatus.RUNNING,
    val kind: SessionKind = SessionKind.FOCUS,
    val durationMs: Long = DEFAULT_FOCUS_MINUTES * 60_000L,
    val remainingMs: Long = durationMs,
    val startedAtMs: Long,
    val segmentElapsedMs: Long? = null,
    val bootCount: Int = -1,
    val deadlineWallMs: Long? = null,
    val endedAtMs: Long? = null,
    val title: String = "",
    val note: String = "",
    val generation: String = UUID.randomUUID().toString(),
    val activeSlot: Int? = 1,
    val reviewed: Boolean = false,
    val alertClaimed: Boolean = false,
)

@Serializable
@Entity(tableName = "task_preferences", foreignKeys = [
    ForeignKey(entity = TaskRecord::class, parentColumns = ["id"], childColumns = ["taskId"], onDelete = ForeignKey.CASCADE)
])
data class TaskPreferencesRecord(
    @PrimaryKey val taskId: String,
    val focusMinutes: Int = DEFAULT_FOCUS_MINUTES,
    val reminderMinuteOfDay: Int? = null,
    val reminderEnabled: Boolean = false,
    val revision: String = UUID.randomUUID().toString(),
    val nextReminderAtMs: Long? = null,
    val followUpAtMs: Long? = null,
    val deliveryDate: String? = null,
    val deliveredCount: Int = 0,
    val suppressedDate: String? = null,
)

fun validateFocusMinutes(minutes: Int) { require(minutes in 1..180) { "Choose a duration from 1 to 180 minutes." } }
