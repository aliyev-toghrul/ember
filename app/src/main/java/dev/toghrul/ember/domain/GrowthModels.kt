package dev.toghrul.ember.domain

import androidx.room.*
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "outcomes", indices = [Index(value = ["taskId", "activeSlot"], unique = true)], foreignKeys = [
    ForeignKey(entity = TaskRecord::class, parentColumns = ["id"], childColumns = ["taskId"], onDelete = ForeignKey.CASCADE)
])
data class OutcomeRecord(@PrimaryKey val id: String, val taskId: String, val title: String,
    val activeSlot: Int? = 1, val completed: Boolean = false, val archived: Boolean = false)

@Serializable
@Entity(tableName = "milestones", indices = [Index(value = ["outcomeId", "currentSlot"], unique = true)], foreignKeys = [
    ForeignKey(entity = OutcomeRecord::class, parentColumns = ["id"], childColumns = ["outcomeId"], onDelete = ForeignKey.CASCADE)
])
data class MilestoneRecord(@PrimaryKey val id: String, val outcomeId: String, val title: String,
    val finishCondition: String, val position: Int, val completed: Boolean = false,
    val currentSlot: Int? = null, val archived: Boolean = false)

@Serializable enum class Assistance { NOT_RECORDED, INDEPENDENT, HINTS, REVIEW, ASSISTED_IMPLEMENTATION }
fun Assistance.label(): String = when (this) {
    Assistance.NOT_RECORDED -> "Not recorded"
    Assistance.INDEPENDENT -> "Independent"
    Assistance.HINTS -> "Hints / explanation"
    Assistance.REVIEW -> "Review"
    Assistance.ASSISTED_IMPLEMENTATION -> "Assisted implementation"
}

/** Context is captured at start; user-owned reflection can be saved even after an early stop. */
@Serializable
@Entity(tableName = "work_records", indices = [Index("milestoneId"), Index("sourceSessionId")], foreignKeys = [
    ForeignKey(entity = SessionRecord::class, parentColumns = ["id"], childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE),
    ForeignKey(entity = MilestoneRecord::class, parentColumns = ["id"], childColumns = ["milestoneId"]),
    ForeignKey(entity = SessionRecord::class, parentColumns = ["id"], childColumns = ["sourceSessionId"])
])
data class WorkRecord(@PrimaryKey val sessionId: String, val milestoneId: String? = null,
    val firstStep: String = "", val expectedResult: String = "", val blocker: String = "",
    val independentWork: String = "", val assistance: Assistance = Assistance.NOT_RECORDED,
    val artifactUrl: String = "", val sourceSessionId: String? = null, val savedAtMs: Long? = null,
    val revision: String = "initial")

@Serializable
@Entity(tableName = "recall_prompts", indices = [Index("sourceSessionId")], foreignKeys = [
    ForeignKey(entity = SessionRecord::class, parentColumns = ["id"], childColumns = ["sourceSessionId"], onDelete = ForeignKey.CASCADE)
])
data class RecallPromptRecord(@PrimaryKey val id: String, val sourceSessionId: String,
    val question: String, val reference: String, val nextDate: String? = null,
    val archived: Boolean = false, val revision: String)

@Serializable enum class RecallAssessment { RECALLED, NEEDED_HELP, NOT_YET }
fun RecallAssessment.label(): String = when (this) {
    RecallAssessment.RECALLED -> "Recalled"
    RecallAssessment.NEEDED_HELP -> "Needed help"
    RecallAssessment.NOT_YET -> "Not yet"
}
@Serializable
@Entity(tableName = "recall_attempts", indices = [Index("promptId")], foreignKeys = [
    ForeignKey(entity = RecallPromptRecord::class, parentColumns = ["id"], childColumns = ["promptId"], onDelete = ForeignKey.CASCADE)
])
data class RecallAttemptRecord(@PrimaryKey val id: String, val promptId: String, val question: String,
    val reference: String, val answer: String, val mental: Boolean, val assessment: RecallAssessment,
    val reviewedAtMs: Long)
