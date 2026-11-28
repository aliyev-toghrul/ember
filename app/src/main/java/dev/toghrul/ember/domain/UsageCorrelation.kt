package dev.toghrul.ember.domain

import dev.toghrul.ember.data.UsageIntervalRecord
import dev.toghrul.ember.data.UsageSourceRecord
import dev.toghrul.ember.data.UsageWindowMetadata
import dev.toghrul.ember.data.UsageWindowRecord
import kotlinx.serialization.json.Json

enum class ExposureCoverage {
    VERIFIED_COMPLETE,
    PARTIAL,
    UNAVAILABLE_NO_PERMISSION,
    UNAVAILABLE_NO_DATA,
    UNAVAILABLE_LOCKED,
}

/**
 * Phone-usage exposure during a recorded focus session.
 * `exposureMs == null` means telemetry was unavailable (never zero);
 * `exposureMs == 0L` is emitted only when telemetry actually covered the session window.
 */
data class PhoneExposureResult(
    val exposureMs: Long?,
    val pickupOrSwitchCount: Int?,
    val coverageStatus: ExposureCoverage,
    val topPackages: List<Pair<String, Long>> = emptyList(),
)

object UsageCorrelation {
    private val json = Json { ignoreUnknownKeys = true }

    fun correlateSession(
        sessionStartMs: Long,
        sessionEndMs: Long,
        usageWindows: List<UsageWindowRecord>,
        usageIntervals: List<UsageIntervalRecord>,
        usageSource: UsageSourceRecord?,
        excludedPackages: Set<String> = emptySet(),
        userLocked: Boolean = false,
    ): PhoneExposureResult {
        if (userLocked) {
            return PhoneExposureResult(null, null, ExposureCoverage.UNAVAILABLE_LOCKED)
        }
        if (usageSource == null || !usageSource.enabled || usageSource.awaitingAccess) {
            return PhoneExposureResult(null, null, ExposureCoverage.UNAVAILABLE_NO_PERMISSION)
        }
        if (sessionEndMs <= sessionStartMs) {
            return PhoneExposureResult(null, null, ExposureCoverage.UNAVAILABLE_NO_DATA)
        }
        val sessionRange = UsageRange(sessionStartMs, sessionEndMs)
        val overlappingWindows = usageWindows.filter {
            it.deviceId == usageSource.deviceId &&
                it.effectiveEndMs > sessionStartMs &&
                it.effectiveStartMs < sessionEndMs
        }
        if (overlappingWindows.isEmpty()) {
            return PhoneExposureResult(null, null, ExposureCoverage.UNAVAILABLE_NO_DATA)
        }

        val parsedMeta = overlappingWindows.mapNotNull { w ->
            runCatching { json.decodeFromString<UsageWindowMetadata>(w.metadataJson) }.getOrNull()
        }
        val clippedReads = mergeUsageRanges(
            parsedMeta.flatMap { it.readRanges }.mapNotNull { intersectUsage(it, sessionRange) },
        )
        val readMs = clippedReads.sumOf { it.endMs - it.startMs }
        if (readMs <= 0L) {
            return PhoneExposureResult(null, null, ExposureCoverage.UNAVAILABLE_NO_DATA)
        }

        val hasGaps = parsedMeta.any { meta ->
            meta.unreadRanges.any { intersectUsage(it.range, sessionRange) != null }
        }
        val hasUncertainties = parsedMeta.any { meta ->
            meta.uncertainRanges.any { intersectUsage(it.range, sessionRange) != null }
        }
        val relevantIntervals = usageIntervals.filter {
            it.deviceId == usageSource.deviceId &&
                it.endMs > sessionStartMs &&
                it.startMs < sessionEndMs &&
                it.packageName !in excludedPackages
        }
        val hasProvisional = relevantIntervals.any { it.provisional }
        val fullCoverage = readMs == (sessionEndMs - sessionStartMs) && !hasGaps && !hasUncertainties && !hasProvisional
        val coverageStatus = if (fullCoverage) ExposureCoverage.VERIFIED_COMPLETE else ExposureCoverage.PARTIAL

        val clippedRanges = relevantIntervals.mapNotNull { interval ->
            intersectUsage(UsageRange(interval.startMs, interval.endMs), sessionRange)?.let { interval to it }
        }
        val exposureMs = unionDuration(clippedRanges.map { it.second }, sessionRange)
        val pickupOrSwitchCount = clippedRanges
            .sortedWith(compareBy<Pair<UsageIntervalRecord, UsageRange>> { it.second.startMs }.thenBy { it.first.packageName })
            .fold(Pair<String?, Int>(null, 0)) { (prevPkg, count), (rec, _) ->
                if (prevPkg != rec.packageName) rec.packageName to (count + 1) else prevPkg to count
            }.second
        val topPackages = clippedRanges
            .groupBy { it.first.packageName }
            .map { (pkg, rows) -> pkg to unionDuration(rows.map { it.second }, sessionRange) }
            .filter { it.second > 0L }
            .sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })

        return PhoneExposureResult(
            exposureMs = exposureMs,
            pickupOrSwitchCount = pickupOrSwitchCount,
            coverageStatus = coverageStatus,
            topPackages = topPackages,
        )
    }
}
