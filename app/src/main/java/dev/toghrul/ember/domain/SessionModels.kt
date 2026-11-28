package dev.toghrul.ember.domain

import androidx.room.*
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.util.UUID

/** Prefilled suggestion only. Any duration up to [MAX_SESSION_MINUTES] is accepted. */
const val DEFAULT_FOCUS_MINUTES = 50
const val MAX_SESSION_MINUTES = 24 * 60
const val BREAK_DURATION_MS = 600_000L

data class ClockReading(val wallMs: Long, val elapsedMs: Long, val bootCount: Int)
@Serializable enum class SessionStatus { RUNNING, PAUSED, FINISHED, CANCELLED, INTERRUPTED }
@Serializable enum class SessionKind { FOCUS, BREAK }

object TimingModeSerializer : KSerializer<TimingMode> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("TimingMode", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: TimingMode) = encoder.encodeString(value.name)
    override fun deserialize(decoder: Decoder): TimingMode = when (val raw = decoder.decodeString()) {
        "FLEXIBLE", "COUNTDOWN" -> TimingMode.COUNTDOWN
        "OPEN_STOPWATCH" -> TimingMode.OPEN_STOPWATCH
        "MANUAL_LOG" -> TimingMode.MANUAL_LOG
        else -> throw SerializationException("Unknown TimingMode: $raw")
    }
}

@Serializable(with = TimingModeSerializer::class)
enum class TimingMode { COUNTDOWN, OPEN_STOPWATCH, MANUAL_LOG }

@Serializable enum class SessionOutcome { PROGRESSED, COMPLETED_TASK, BLOCKED, ABANDONED, PAUSED_FOR_LATER }

@Serializable enum class HybridGoalTag {
    TIME_EFFICIENCY,
    LEARNING_OUTPUT,
    CONSISTENCY,
    CONCENTRATION,
    ENERGY_MANAGEMENT,
    WELL_BEING,
}

@Serializable enum class SessionIntervalKind { ACTIVE, BREAK, INTERRUPTION }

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
    @ColumnInfo(defaultValue = "COUNTDOWN") val timingMode: TimingMode = TimingMode.COUNTDOWN,
    val activeDurationMs: Long? = null,
    val breakDurationMs: Long? = null,
    val interruptionCount: Int? = null,
    val expectedDurationMs: Long? = null,
    val difficultyRating: Int? = null,
    val focusRating: Int? = null,
    val startingEnergy: Int? = null,
    val endingEnergy: Int? = null,
    val outcome: SessionOutcome? = null,
    val hybridGoalTag: HybridGoalTag? = null,
)

@Serializable
@Entity(
    tableName = "session_intervals",
    indices = [Index(value = ["sessionId", "startedAtMs"])],
    foreignKeys = [
        ForeignKey(
            entity = SessionRecord::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SessionIntervalRecord(
    @PrimaryKey val id: String,
    val sessionId: String,
    val kind: SessionIntervalKind,
    val startedAtMs: Long,
    val endedAtMs: Long? = null,
    val note: String? = null,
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
