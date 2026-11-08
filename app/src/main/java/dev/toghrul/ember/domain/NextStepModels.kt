package dev.toghrul.ember.domain

import androidx.room.*
import kotlinx.serialization.Serializable

const val MAX_NEXT_STEP_LENGTH = 300

@Serializable
@Entity(tableName = "next_steps", indices = [Index("taskId"), Index(value = ["taskId", "activeSlot"], unique = true)], foreignKeys = [
    ForeignKey(entity = TaskRecord::class, parentColumns = ["id"], childColumns = ["taskId"], onDelete = ForeignKey.CASCADE)
])
data class NextStepRecord(
    @PrimaryKey val id: String,
    val taskId: String,
    val text: String,
    val createdAtMs: Long,
    val closedAtMs: Long? = null,
    val completed: Boolean = false,
    val activeSlot: Int? = 1,
)

fun currentNextStep(taskId: String, steps: List<NextStepRecord>): NextStepRecord? =
    steps.firstOrNull { it.taskId == taskId && it.activeSlot != null }
