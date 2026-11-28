package dev.toghrul.ember.domain

import java.time.LocalDate

data class DescriptiveSummary(
    val n: Int,
    val nMissing: Int,
    val completenessRate: Double?,
    val median: Double?,
    val iqr: Double?,
    val q25: Double?,
    val q75: Double?,
    val min: Double?,
    val max: Double?,
    val mean: Double?,
    val sd: Double?,
    val ciLow: Double?,
    val ciHigh: Double?,
    val note: String,
)

data class CorrelationResult(
    val n: Int,
    val kendallTauB: Double?,
    val spearmanRho: Double?,
    val ciLow: Double?,
    val ciHigh: Double?,
    val note: String,
)

data class Ar1Diagnostics(
    val nPairs: Int,
    val r1: Double?,
    val durbinWatson: Double?,
    val autocorrelationPresent: Boolean?,
    val note: String,
)

data class LabeledAllocation(
    val key: String,
    val label: String,
    val totalMinutes: Double,
    val sessionCount: Int,
    val share: Double,
)

data class TimeAllocationDimension(
    val totalActiveMinutes: Double?,
    val dailyActiveMinutes: DescriptiveSummary,
    val byCategory: List<LabeledAllocation>,
    val byPriority: List<LabeledAllocation>,
    val byGoalPillar: List<LabeledAllocation>,
    val byTask: List<LabeledAllocation>,
)

data class DurationDistributionsDimension(
    val overallMinutes: DescriptiveSummary,
    val byTask: Map<String, DescriptiveSummary>,
    val byTimingMode: Map<TimingMode, DescriptiveSummary>,
)

data class PlannedVsActualDimension(
    val signedErrorMinutes: DescriptiveSummary,
    val absoluteErrorMinutes: DescriptiveSummary,
    val ratioActualToExpected: DescriptiveSummary,
    val byDifficulty: Map<Int, DescriptiveSummary>,
)

data class FocusDifficultyDimension(
    val focusSummary: DescriptiveSummary,
    val difficultySummary: DescriptiveSummary,
    val focusCounts: Map<Int, Int>,
    val difficultyCounts: Map<Int, Int>,
    val focusVsInterruptions: CorrelationResult,
    val focusVsBreaks: CorrelationResult,
    val focusVsExposure: CorrelationResult,
)

data class EnergyDimension(
    val startingEnergy: DescriptiveSummary,
    val endingEnergy: DescriptiveSummary,
    val energyDelta: DescriptiveSummary,
    val focusByStartingEnergyStratum: Map<String, DescriptiveSummary>,
)

data class OutcomesDimension(
    val counts: Map<SessionOutcome, Int>,
    val proportions: Map<SessionOutcome, Double>,
    val recordedCount: Int,
    val missingCount: Int,
    val sessionsPerTask: Map<String, Int>,
)

data class PhoneExposureDimension(
    val exposureMinutes: DescriptiveSummary,
    val pickupOrSwitchCount: DescriptiveSummary,
    val coverageCounts: Map<ExposureCoverage, Int>,
    val focusByExposureStratum: Map<String, DescriptiveSummary>,
    val topPackages: List<LabeledAllocation>,
)

data class OpportunityCostDimension(
    val totalAvailableMinutes: Long?,
    val totalLoggedActiveMinutes: Double?,
    val utilizationRatio: DescriptiveSummary,
    val daysWithBudget: Int,
    val daysMissingBudget: Int,
    val dailyForegroundUsageMinutes: DescriptiveSummary,
)

enum class DayCellStatus { RECORDED, REST_DAY, ILLNESS_DAY, UNLOGGED }

data class CalendarDayPoint(
    val date: LocalDate,
    val status: DayCellStatus,
    val activeMinutes: Double?,
    val sessionCount: Int,
    val availableMinutes: Int?,
)

data class TemporalPatternsDimension(
    val weekdayActiveMinutes: DescriptiveSummary,
    val weekendActiveMinutes: DescriptiveSummary,
    val dailyAr1: Ar1Diagnostics,
    val days: List<CalendarDayPoint>,
    val restDayCount: Int,
    val illnessDayCount: Int,
    val unloggedDayCount: Int,
)

data class ExperimentAdequacyStatus(
    val config: ExperimentConfigRecord?,
    val elapsedDays: Int,
    val targetDays: Int,
    val activeLoggedDays: Int,
    val totalStudySessions: Int,
    val pairedForecastSessions: Int,
    val verifiedExposureSessions: Int,
    val meetsA1ActiveDays: Boolean,
    val meetsA2Sessions: Boolean,
    val meetsA3PairedForecasts: Boolean,
    val meetsA4Telemetry: Boolean,
    val recommendsExtension: Boolean,
    val reactivityDays1To5MedianMin: Double?,
    val reactivityDays6PlusMedianMin: Double?,
    val summaryNote: String,
)

data class DataCompletenessDimension(
    val totalDaysInWindow: Int,
    val activeDaysCount: Int,
    val activeDayRate: Double?,
    val fieldCompleteness: Map<String, Double?>,
    val experimentAdequacy: ExperimentAdequacyStatus,
)

data class AnalyticsReport(
    val firstDate: LocalDate,
    val lastDate: LocalDate,
    val sessionCount: Int,
    val timeAllocation: TimeAllocationDimension,
    val durationDistributions: DurationDistributionsDimension,
    val plannedVsActual: PlannedVsActualDimension,
    val focusAndDifficulty: FocusDifficultyDimension,
    val energy: EnergyDimension,
    val outcomes: OutcomesDimension,
    val phoneExposure: PhoneExposureDimension,
    val opportunityCost: OpportunityCostDimension,
    val temporalPatterns: TemporalPatternsDimension,
    val dataCompleteness: DataCompletenessDimension,
)
