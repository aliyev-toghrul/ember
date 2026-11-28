package dev.toghrul.ember.domain

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "available_time_entries",
    indices = [Index("date")],
)
data class AvailableTimeEntryRecord(
    @PrimaryKey val id: String,
    val date: String,
    val windowStartMs: Long? = null,
    val windowEndMs: Long? = null,
    val availableMinutes: Int,
    val note: String? = null,
    val createdAtMs: Long,
)
