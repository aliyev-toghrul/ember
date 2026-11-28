package dev.toghrul.ember.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class AnalyticsEngineTest {
    @Test fun quantileR7MatchesLinearInterpolationSpec() {
        val data = listOf(10.0, 20.0, 30.0, 40.0)
        assertEquals(17.5, AnalyticsEngine.quantileR7(data, 0.25), 1e-9)
        assertEquals(25.0, AnalyticsEngine.quantileR7(data, 0.50), 1e-9)
        assertEquals(32.5, AnalyticsEngine.quantileR7(data, 0.75), 1e-9)
    }

    @Test fun smallSampleSuppressesCiAndCorrelations() {
        val s = AnalyticsEngine.summarize(listOf(10.0, 20.0, 30.0, 40.0), nMissing = 2)
        assertEquals(4, s.n)
        assertEquals(2, s.nMissing)
        assertEquals(4.0 / 6.0, s.completenessRate!!, 1e-9)
        assertNull(s.ciLow)
        assertNull(s.ciHigh)
        assertTrue("insufficient_sample" in s.note)

        val c = AnalyticsEngine.correlate(listOf(1.0 to 2.0, 2.0 to 3.0, 3.0 to 4.0, 4.0 to 5.0))
        assertNull(c.kendallTauB)
        assertNull(c.spearmanRho)
        assertTrue("insufficient_sample" in c.note)
    }

    @Test fun zeroVarianceAndZeroIqrSkewSuppressDeceptiveCis() {
        val constant = AnalyticsEngine.summarize(List(8) { 4.0 })
        assertNull(constant.ciLow)
        assertTrue("zero_variance" in constant.note)

        val skewed = AnalyticsEngine.summarize(listOf(4.0, 4.0, 4.0, 4.0, 4.0, 4.0, 4.0, 5.0))
        assertEquals(4.0, skewed.median!!, 1e-9)
        assertEquals(0.0, skewed.iqr!!, 1e-9)
        assertTrue(skewed.sd!! > 0.0)
        assertNull(skewed.ciLow)
        assertNull(skewed.ciHigh)
        assertTrue("zero_iqr_skew" in skewed.note)
    }

    @Test fun bootstrapIsDeterministicAndKendallHandlesTies() {
        val values = listOf(12.0, 18.0, 25.0, 30.0, 22.0, 40.0, 35.0, 28.0, 50.0, 45.0)
        val a = AnalyticsEngine.summarize(values)
        val b = AnalyticsEngine.summarize(values)
        assertNotNull(a.ciLow)
        assertNotNull(a.ciHigh)
        assertEquals(a.ciLow, b.ciLow)
        assertEquals(a.ciHigh, b.ciHigh)

        val pairs = listOf(1.0 to 1.0, 2.0 to 2.0, 2.0 to 3.0, 3.0 to 3.0, 4.0 to 4.0, 5.0 to 5.0)
        val corr = AnalyticsEngine.correlate(pairs)
        assertNotNull(corr.kendallTauB)
        assertTrue(corr.kendallTauB!! > 0.7)
        assertNotNull(corr.spearmanRho)
    }

    @Test fun dailyAr1NeverBridgesCalendarGaps() {
        val start = LocalDate.of(2026, 11, 1)
        // Alternate every other day -> 0 consecutive pairs despite 12 observations
        val gapped = (0 until 12).map { start.plusDays((it * 2).toLong()) to (it + 1).toDouble() }
        val diag = AnalyticsEngine.ar1Daily(gapped)
        assertEquals(0, diag.nPairs)
        assertNull(diag.r1)
        assertEquals("insufficient_sample", diag.note)

        // 12 consecutive days trending upward -> strong positive AR(1)
        val trend = (0 until 12).map { start.plusDays(it.toLong()) to (it * 5.0) }
        val diagTrend = AnalyticsEngine.ar1Daily(trend)
        assertEquals(11, diagTrend.nPairs)
        assertNotNull(diagTrend.r1)
        assertEquals(true, diagTrend.autocorrelationPresent)
    }

    @Test fun fullTenDimensionAnalysisRespectsNullVsZeroAndAdequacy() {
        val zone = ZoneId.of("UTC")
        val day1 = LocalDate.of(2026, 11, 1)
        val task = TaskRecord("t1", "Algorithms", categoryId = "cat1", priority = TaskPriority.HIGH.value, createdAt = 1L)
        val cat = CategoryRecord("cat1", "Study")
        val sessions = (0 until 6).map { i ->
            val startMs = day1.plusDays(i.toLong()).atStartOfDay(zone).toInstant().toEpochMilli() + 3_600_000L
            SessionRecord(
                id = "s$i",
                taskId = "t1",
                status = SessionStatus.FINISHED,
                durationMs = (30 + i * 5) * 60_000L,
                remainingMs = 0L,
                startedAtMs = startMs,
                endedAtMs = startMs + (30 + i * 5) * 60_000L,
                activeSlot = null,
                timingMode = TimingMode.COUNTDOWN,
                activeDurationMs = (30 + i * 5) * 60_000L,
                breakDurationMs = i * 60_000L,
                interruptionCount = i % 3,
                expectedDurationMs = if (i < 5) 35 * 60_000L else null,
                difficultyRating = (i % 5) + 1,
                focusRating = if (i < 5) ((i % 4) + 2) else null,
                startingEnergy = 3,
                endingEnergy = if (i < 5) 4 else null,
                outcome = SessionOutcome.PROGRESSED,
                hybridGoalTag = HybridGoalTag.LEARNING_OUTPUT,
            )
        }
        val budgets = listOf(AvailableTimeEntryRecord("b1", day1.toString(), availableMinutes = 60, createdAtMs = 1L))
        val checkins = listOf(DailyCheckinRecord(day1.plusDays(6).toString(), DailyCheckinStatus.REST_DAY, recordedAtMs = 1L, updatedAtMs = 1L))
        val exp = ExperimentConfigRecord("default", day1.toString(), 30, day1.plusDays(29).toString(), 0, status = ExperimentStatus.ACTIVE, createdAtMs = 1L, updatedAtMs = 1L)

        val report = AnalyticsEngine.analyze(
            tasks = listOf(task),
            categories = listOf(cat),
            sessions = sessions,
            availableTimeEntries = budgets,
            dailyCheckins = checkins,
            experimentConfigs = listOf(exp),
            usageWindows = emptyList(),
            usageIntervals = emptyList(),
            usageSource = null,
            firstDate = day1,
            lastDate = day1.plusDays(7),
            zone = zone,
        )

        assertEquals(6, report.sessionCount)
        assertEquals(1, report.plannedVsActual.signedErrorMinutes.nMissing)
        assertEquals(5, report.plannedVsActual.signedErrorMinutes.n)
        assertEquals(1, report.focusAndDifficulty.focusSummary.nMissing)
        assertNull("Unavailable usage must stay NULL, never 0", report.phoneExposure.exposureMinutes.median)
        assertEquals(6, report.phoneExposure.coverageCounts[ExposureCoverage.UNAVAILABLE_NO_PERMISSION])
        assertEquals(1, report.temporalPatterns.restDayCount)
        assertEquals(1, report.temporalPatterns.unloggedDayCount)
        assertEquals(60L, report.opportunityCost.totalAvailableMinutes)
        assertEquals(6, report.dataCompleteness.experimentAdequacy.totalStudySessions)
        assertFalse(report.dataCompleteness.experimentAdequacy.meetsA2Sessions)
    }
}
