package dev.toghrul.ember.domain

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
enum class ExperimentStatus { NOT_STARTED, ACTIVE, COMPLETED, STOPPED_EARLY }

@Serializable
enum class ExperimentHardwareMode { STANDARD, HARDWARE_BLOCKED }

@Serializable
@Entity(tableName = "experiment_config")
data class ExperimentConfigRecord(
    @PrimaryKey val id: String = "default",
    val startDate: String,
    @ColumnInfo(defaultValue = "30") val primaryDays: Int = 30,
    val plannedEndDate: String,
    @ColumnInfo(defaultValue = "0") val extensionCount: Int = 0,
    val extensionReason: String? = null,
    @ColumnInfo(defaultValue = "ACTIVE") val status: ExperimentStatus = ExperimentStatus.ACTIVE,
    val stopReason: String? = null,
    @ColumnInfo(defaultValue = "STANDARD") val hardwareMode: ExperimentHardwareMode = ExperimentHardwareMode.STANDARD,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Serializable
enum class DailyCheckinStatus { ACTIVE_LOGGED, REST_DAY, ILLNESS_DAY }

@Serializable
@Entity(tableName = "daily_checkins")
data class DailyCheckinRecord(
    @PrimaryKey val date: String,
    val status: DailyCheckinStatus,
    val note: String? = null,
    val recordedAtMs: Long,
    val updatedAtMs: Long,
)
