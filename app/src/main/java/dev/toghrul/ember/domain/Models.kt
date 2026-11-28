package dev.toghrul.ember.domain

import androidx.room.*
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "categories", indices = [Index(value = ["name"], unique = true)])
data class CategoryRecord(
    @PrimaryKey val id: String,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
)

@Serializable
enum class TaskSourceProvider { LOCAL, GOOGLE_TASKS }

enum class TaskPriority(val value: Int) {
    LOW(1), MEDIUM(2), HIGH(3), URGENT(4);
    companion object {
        fun fromValue(value: Int): TaskPriority = entries.firstOrNull { it.value == value } ?: MEDIUM
    }
}

@Serializable
@Entity(
    tableName = "tasks",
    indices = [
        Index("categoryId"),
        Index(value = ["sourceProvider", "externalTaskId"], unique = true),
    ],
    foreignKeys = [
        ForeignKey(entity = CategoryRecord::class, parentColumns = ["id"], childColumns = ["categoryId"]),
    ],
)
data class TaskRecord(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val categoryId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val icon: Int = 0,
    val accent: Int = 0,
    val archived: Boolean = false,
    @ColumnInfo(defaultValue = "2") val priority: Int = TaskPriority.MEDIUM.value,
    val dueDate: String? = null,
    @ColumnInfo(defaultValue = "LOCAL") val sourceProvider: TaskSourceProvider = TaskSourceProvider.LOCAL,
    val externalTaskId: String? = null,
    val externalListId: String? = null,
    val externalEtag: String? = null,
    val externalUpdatedAtMs: Long? = null,
    @ColumnInfo(defaultValue = "0") val externalDeleted: Boolean = false,
    @ColumnInfo(defaultValue = "0") val externalHidden: Boolean = false,
    val lastSyncedAtMs: Long? = null,
)

@Serializable
@Entity(tableName = "completions", primaryKeys = ["taskId", "date"], foreignKeys = [
    ForeignKey(entity = TaskRecord::class, parentColumns = ["id"], childColumns = ["taskId"], onDelete = ForeignKey.CASCADE),
])
data class CompletionRecord(val taskId: String, val date: String, val zone: String, val note: String = "")

data class TaskStats(val current: Int, val best: Int, val total: Int, val completedToday: Boolean)
data class RankedTask(val task: TaskRecord, val count: Int, val current: Int)

fun validateTaskFields(name: String, description: String, icon: Int, accent: Int) {
    require(name.trim().length in 1..80) { "Enter a task name with 1–80 characters." }
    require(description.length <= 2000) { "Keep the description within 2,000 characters." }
    require(icon in 0..5 && accent in 0..4) { "Choose a supported icon and color." }
}
