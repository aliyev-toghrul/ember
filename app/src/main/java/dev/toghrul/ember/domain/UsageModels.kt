package dev.toghrul.ember.domain

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.ZoneId

const val USAGE_METRIC = "ANDROID_RESUMED_ESTIMATE_V1"

@Serializable
data class UsageRange(val startMs: Long, val endMs: Long) {
    init { require(startMs < endMs) }
}
data class UsageRequest(val requestId: String, val deviceId: String, val day: LocalDate, val zoneId: String, val evaluatedAtMs: Long) {
    fun elapsedRange(): UsageRange? {
        val start=day.atStartOfDay(ZoneId.of(zoneId)).toInstant().toEpochMilli()
        val end=minOf(day.plusDays(1).atStartOfDay(ZoneId.of(zoneId)).toInstant().toEpochMilli(),evaluatedAtMs)
        return if(end>start) UsageRange(start,end) else null
    }
}
enum class UsageEventType {
    RESUME, PAUSE, STOP, STARTUP, SHUTDOWN,
    SCREEN_INTERACTIVE, SCREEN_NON_INTERACTIVE, KEYGUARD_SHOWN, KEYGUARD_HIDDEN,
    OTHER,
}
data class UsageEvent(val timestampMs: Long, val packageName: String?, val className: String?, val type: UsageEventType, val sourceOrder: Int=0)
@Serializable
data class OpenUsageActivity(val packageName:String,val className:String?,val startMs:Long)
@Serializable
data class ReplayFrontier(val known:Boolean=false,val open:List<OpenUsageActivity> = emptyList())
data class UsageInterval(val packageName:String,val range:UsageRange,val provisional:Boolean=false,
    val episodeId:String="")
data class ReplayResult(val intervals:List<UsageInterval>,val uncertainties:List<CoverageUncertainty>,val knownAtEnd:Boolean,
    val frontier:ReplayFrontier=ReplayFrontier(known=knownAtEnd),val invalidatedEpisodes:Set<String> = emptySet(),
    val closedEpisodes:Map<String,Long> = emptyMap())
enum class UsageAccess { OFF, NEEDS_ACCESS, GRANTED, USER_STORAGE_LOCKED, UNSUPPORTED }
enum class UsagePhase { LOADING, EMPTY, READY, PARTIAL, UNAVAILABLE, ERROR }
enum class UsageRefresh { IDLE, RUNNING, FAILED }
@Serializable
enum class CoverageReason { BEFORE_ENABLED, COLLECTION_STOPPED, ACCESS_UNVERIFIED, SEED_UNKNOWN, OS_HISTORY_UNKNOWN,
    DELAYED_COLLECTION, REBOOT_UNKNOWN, CLOCK_DISCONTINUITY, INSTANCE_AMBIGUITY, OPEN_INTERVAL, RETENTION_PRUNED,
    DELETED, IMPORT_GAP, SOURCE_REQUERY_INCOMPLETE, QUERY_FAILED, STORAGE_LOCKED }
@Serializable
data class CoverageGap(val range:UsageRange,val reason:CoverageReason)
@Serializable
data class CoverageUncertainty(val range:UsageRange,val reason:CoverageReason,val appId:String?=null,val episodeId:String?=null)
enum class UsageProblemCode { COLLECTION_OFF, ACCESS_REQUIRED, STORAGE_LOCKED, UNSUPPORTED, SETTINGS_UNAVAILABLE,
    FUTURE_DATE, NO_ELAPSED_RANGE, BEFORE_ENABLED, OUTSIDE_RETENTION, SOURCE_UNAVAILABLE, QUERY_FAILED, SOURCE_REQUERY_INCOMPLETE, STORE_FAILED }
data class UsageProblem(val code:UsageProblemCode,val retryable:Boolean=false)
data class DeviceDescriptor(val deviceId:String,val displayName:String="This phone",val kind:String="PHONE",
    val collectorId:String="ANDROID_USAGE_EVENTS_V1",val metricId:String=USAGE_METRIC)
data class AppUsageRow(val appId:String,val packageName:String,val label:String?,val observedForegroundMs:Long)
data class UsageCoverage(val readRanges:List<UsageRange>,val unreadRanges:List<CoverageGap>,val uncertainRanges:List<CoverageUncertainty>,
    val lastSuccessfulReadAtMs:Long?,val checkedAtMs:Long,val observedThroughMs:Long?,val retainedFromMs:Long?,
    val reasons:Set<CoverageReason>,val osCompleteness:String="NOT_ATTESTED")
data class UsageDayData(val device:DeviceDescriptor,val range:UsageRange,val apps:List<AppUsageRow>,val observedForegroundMs:Long,val coverage:UsageCoverage)
data class UsagePanelState(val request:UsageRequest,val access:UsageAccess=UsageAccess.OFF,val phase:UsagePhase=UsagePhase.UNAVAILABLE,
    val refresh:UsageRefresh=UsageRefresh.IDLE,val payload:UsageDayData?=null,val problem:UsageProblem?=UsageProblem(UsageProblemCode.COLLECTION_OFF))
