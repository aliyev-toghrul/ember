package dev.toghrul.ember.data

import androidx.room.*
import dev.toghrul.ember.domain.*
import kotlinx.serialization.Serializable

const val USAGE_HOUR_MS = 3_600_000L
const val USAGE_ARCHIVE_ALGORITHM = 1

@Entity(tableName = "usage_sources", indices = [Index(value = ["localSlot"], unique = true)])
data class UsageSourceRecord(
    @PrimaryKey val deviceId: String,
    val displayName: String = "This phone",
    val kind: String = "PHONE",
    val collectorId: String = "ANDROID_USAGE_EVENTS_V1",
    val metricId: String = USAGE_METRIC,
    val localSlot: Int? = null,
    val generation: Long = 0,
    val revision: Long = 0,
    val collectionEpochId: String = "none",
    val enabled: Boolean = false,
    val consentStartMs: Long = 0,
    val readFloorMs: Long = 0,
    val awaitingAccess: Boolean = false,
    val hasObservedAccess: Boolean = false,
    val retainedFromMs: Long = 0,
    val processedThroughMs: Long? = null,
    val frontierJson: String? = null,
    val lastSuccessfulReadAtMs: Long? = null,
    val lastCheckedAtMs: Long? = null,
    val lastBootCount: Int? = null,
    val lastWallMs: Long? = null,
    val lastElapsedMs: Long? = null,
    val lastProblem: String? = null,
    val provisionalFloorMs: Long = 0,
    val replayResetReason: String? = null,
) {
    fun descriptor() = DeviceDescriptor(deviceId,displayName,kind,collectorId,metricId)
}

@Entity(tableName = "usage_windows", primaryKeys = ["deviceId","collectionEpochId","windowStartMs"],
    indices = [Index(value = ["deviceId","effectiveStartMs"])], foreignKeys = [
        ForeignKey(entity = UsageSourceRecord::class,parentColumns = ["deviceId"],childColumns = ["deviceId"],onDelete = ForeignKey.CASCADE)
    ])
data class UsageWindowRecord(
    val deviceId: String, val collectionEpochId: String, val windowStartMs: Long,
    val effectiveStartMs: Long, val effectiveEndMs: Long,
    val capturedAtMs: Long, val checkedAtMs: Long, val sourceRevision: Long,
    val generation: Long, val algorithmVersion: Int, val metadataJson: String,
)

@Entity(tableName = "usage_intervals",
    primaryKeys = ["deviceId","collectionEpochId","windowStartMs","episodeId","startMs","endMs"],
    indices = [Index(value = ["deviceId","collectionEpochId","windowStartMs"]), Index(value = ["deviceId","startMs"])],
    foreignKeys = [ForeignKey(entity = UsageWindowRecord::class,
        parentColumns = ["deviceId","collectionEpochId","windowStartMs"],childColumns = ["deviceId","collectionEpochId","windowStartMs"],onDelete = ForeignKey.CASCADE)])
data class UsageIntervalRecord(
    val deviceId: String, val collectionEpochId: String, val windowStartMs: Long,
    val episodeId: String, val startMs: Long, val endMs: Long, val packageName: String, val provisional: Boolean,
)

@Serializable
data class UsageStoredFrontier(
    val state: ReplayFrontier, val atMs: Long, val bootCount: Int, val wallMs: Long,
    val elapsedMs: Long, val collectionEpochId: String, val generation: Long,
    val algorithmVersion: Int = USAGE_ARCHIVE_ALGORITHM,
)
@Serializable
internal data class UsageWindowMetadata(
    val readRanges: List<UsageRange>, val unreadRanges: List<CoverageGap>,
    val uncertainRanges: List<CoverageUncertainty>, val seed: UsageStoredFrontier? = null,
    val frontier: ReplayFrontier = ReplayFrontier(),
    val frontierContext: UsageStoredFrontier? = null,
)
data class UsageWindowCapture(
    val windowStartMs: Long, val range: UsageRange, val capturedAtMs: Long,
    val readRanges: List<UsageRange>, val replay: ReplayResult,
    val unreadRanges: List<CoverageGap> = emptyList(), val seed: UsageStoredFrontier? = null,
    val checkedAtMs: Long = capturedAtMs, val algorithmVersion: Int = USAGE_ARCHIVE_ALGORITHM,
)
data class UsageWindowBatch(
    val deviceId: String, val collectionEpochId: String, val windows: List<UsageWindowCapture>,
    val processedThroughMs: Long, val frontier: UsageStoredFrontier?,
    val invalidatedEpisodes: Set<String> = emptySet(), val invalidateProvisional: Boolean = false,
    val invalidationReason: CoverageReason = CoverageReason.REBOOT_UNKNOWN,
)
sealed interface UsageCommitResult {
    data class Applied(val revision: Long, val qualified: Boolean = false): UsageCommitResult
    data object Stale: UsageCommitResult
}

data class UsageWindowKey(val deviceId: String,val collectionEpochId: String,val windowStartMs: Long,val effectiveEndMs: Long)
data class UsageSourceCount(val deviceId: String,val count: Long)
data class UsageReplayInvalidation(val source: UsageSourceRecord,val episodes: Set<String>)
data class UsageWindowSpan(val deviceId:String,val collectionEpochId:String,val windowStartMs:Long,
    val effectiveStartMs:Long,val effectiveEndMs:Long)
