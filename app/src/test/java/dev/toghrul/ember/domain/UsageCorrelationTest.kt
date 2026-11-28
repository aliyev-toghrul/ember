package dev.toghrul.ember.domain

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.data.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class UsageCorrelationTest {
    private val json = Json { encodeDefaults = true }

    @Test fun screenOffAndKeyguardBoundOpenForegroundTails() {
        val range = UsageRange(1_000L, 10_000L)
        val events = listOf(
            UsageEvent(2_000L, "com.social.app", "Main", UsageEventType.RESUME, 0),
            UsageEvent(5_000L, "android", null, UsageEventType.SCREEN_NON_INTERACTIVE, 1),
            UsageEvent(6_000L, "com.chat.app", "Chat", UsageEventType.RESUME, 2),
            UsageEvent(7_500L, "android", null, UsageEventType.KEYGUARD_SHOWN, 3),
        )
        val replay = replayUsage(events, range, ReplayFrontier(known = true))
        assertEquals(2, replay.intervals.size)
        assertFalse(replay.intervals.any { it.provisional })
        assertEquals(3_000L, replay.intervals[0].range.endMs - replay.intervals[0].range.startMs)
        assertEquals(1_500L, replay.intervals[1].range.endMs - replay.intervals[1].range.startMs)
        assertTrue(replay.frontier.open.isEmpty())
    }

    @Test fun unavailableStatesReturnNullNeverZero() {
        val disabled = UsageSourceRecord("phone", "This phone", "PHONE", "c", USAGE_METRIC, 1, 1, 1, "ep", enabled = false, 0, 0, false, false, 0)
        val locked = disabled.copy(enabled = true)
        assertEquals(ExposureCoverage.UNAVAILABLE_NO_PERMISSION, UsageCorrelation.correlateSession(100, 1000, emptyList(), emptyList(), disabled).coverageStatus)
        assertNull(UsageCorrelation.correlateSession(100, 1000, emptyList(), emptyList(), disabled).exposureMs)
        assertEquals(ExposureCoverage.UNAVAILABLE_LOCKED, UsageCorrelation.correlateSession(100, 1000, emptyList(), emptyList(), locked, userLocked = true).coverageStatus)
        assertNull(UsageCorrelation.correlateSession(100, 1000, emptyList(), emptyList(), locked, userLocked = true).exposureMs)
        assertEquals(ExposureCoverage.UNAVAILABLE_NO_DATA, UsageCorrelation.correlateSession(100, 1000, emptyList(), emptyList(), locked).coverageStatus)
        assertNull(UsageCorrelation.correlateSession(100, 1000, emptyList(), emptyList(), locked).exposureMs)
    }

    @Test fun verifiedCompleteDistinguishesZeroFromExposureAndSupportsAllowlist() {
        val src = UsageSourceRecord("phone", "This phone", "PHONE", "c", USAGE_METRIC, 1, 1, 1, "ep", enabled = true, 0, 0, false, true, 0)
        val meta = UsageWindowMetadata(readRanges = listOf(UsageRange(0L, 3_600_000L)), unreadRanges = emptyList(), uncertainRanges = emptyList())
        val win = UsageWindowRecord("phone", "ep", 0L, 0L, 3_600_000L, 3_600_000L, 3_600_000L, 1L, 1L, 1, json.encodeToString(meta))

        val zeroRes = UsageCorrelation.correlateSession(600_000L, 1_800_000L, listOf(win), emptyList(), src)
        assertEquals(ExposureCoverage.VERIFIED_COMPLETE, zeroRes.coverageStatus)
        assertEquals(0L, zeroRes.exposureMs)
        assertEquals(0, zeroRes.pickupOrSwitchCount)

        val intervals = listOf(
            UsageIntervalRecord("phone", "ep", 0L, "a".repeat(64), 700_000L, 820_000L, "com.social.app", false),
            UsageIntervalRecord("phone", "ep", 0L, "b".repeat(64), 900_000L, 1_020_000L, "com.work.docs", false),
        )
        val fullRes = UsageCorrelation.correlateSession(600_000L, 1_800_000L, listOf(win), intervals, src)
        assertEquals(ExposureCoverage.VERIFIED_COMPLETE, fullRes.coverageStatus)
        assertEquals(240_000L, fullRes.exposureMs)
        assertEquals(2, fullRes.pickupOrSwitchCount)

        val allowlisted = UsageCorrelation.correlateSession(600_000L, 1_800_000L, listOf(win), intervals, src, excludedPackages = setOf("com.work.docs"))
        assertEquals(120_000L, allowlisted.exposureMs)
        assertEquals(1, allowlisted.pickupOrSwitchCount)
    }

    @Test fun activeExperimentProtectsUsageRetentionPast30Days() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, EmberDatabase::class.java).allowMainThreadQueries().build()
        try {
            val day1 = LocalDate.of(2026, 9, 1)
            val day1Ms = day1.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val day45Ms = day1.plusDays(45).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val alignedWindow = Math.floorDiv(day1Ms, USAGE_HOUR_MS) * USAGE_HOUR_MS + USAGE_HOUR_MS

            db.dao().saveExperimentConfig(
                ExperimentConfigRecord(
                    id = "default",
                    startDate = day1.toString(),
                    primaryDays = 30,
                    plannedEndDate = day1.plusDays(43).toString(),
                    extensionCount = 1,
                    status = ExperimentStatus.ACTIVE,
                    createdAtMs = day1Ms,
                    updatedAtMs = day1Ms,
                ),
            )
            val usageStore = UsageStore(db, "phone") { ClockReading(day45Ms, 1000L, 1) }
            usageStore.ensureLocal(UsageSettings("phone", enabled = true, consentStartMs = alignedWindow, collectionEpochId = "ep"))
            val src = usageStore.source()
            val batch = UsageWindowBatch(
                deviceId = "phone",
                collectionEpochId = "ep",
                windows = listOf(
                    UsageWindowCapture(
                        windowStartMs = alignedWindow,
                        range = UsageRange(alignedWindow, alignedWindow + USAGE_HOUR_MS),
                        capturedAtMs = alignedWindow + USAGE_HOUR_MS,
                        checkedAtMs = alignedWindow + USAGE_HOUR_MS,
                        readRanges = listOf(UsageRange(alignedWindow, alignedWindow + USAGE_HOUR_MS)),
                        unreadRanges = emptyList(),
                        seed = null,
                        replay = ReplayResult(emptyList(), emptyList(), true),
                    ),
                ),
                processedThroughMs = alignedWindow + USAGE_HOUR_MS,
                frontier = null,
            )
            val committed = usageStore.replaceWindows(batch, src.generation, src.revision)
            assertTrue(committed is UsageCommitResult.Applied)
            usageStore.maintainRetention()
            assertEquals("Active 45-day study window must not be pruned at 30 days", 1, db.usageDao().windowCount("phone"))
        } finally {
            db.close()
        }
    }
}
