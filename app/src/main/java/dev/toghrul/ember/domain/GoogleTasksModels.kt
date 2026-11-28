package dev.toghrul.ember.domain

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "google_task_lists")
data class GoogleTaskListRecord(
    @PrimaryKey val externalListId: String,
    val title: String,
    val etag: String? = null,
    val updatedAtMs: Long? = null,
    val lastSyncedAtMs: Long,
)

@Serializable
@Entity(tableName = "sync_state")
data class SyncStateRecord(
    @PrimaryKey val provider: String,
    val cursorUpdatedMin: String? = null,
    val lastSyncAtMs: Long? = null,
    val lastStatus: String,
    val lastError: String? = null,
)
