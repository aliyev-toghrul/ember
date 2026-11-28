package dev.toghrul.ember.domain

import dev.toghrul.ember.data.UsageIntervalRecord
import dev.toghrul.ember.data.UsageSourceRecord
import dev.toghrul.ember.data.UsageWindowRecord
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Pure-JVM descriptive and N-of-1 associational analytics engine.
 * Implements `docs/research/statistical-analysis-plan.md` verbatim:
 * - Descriptive-first (median, IQR, R-7 quantiles, n, nMissing, completenessRate).
 * - NULL != 0 everywhere; never imputes missing values.
 * - Zero synthetic productivity scores and zero causal phrasing.
 * - n < 5 suppresses CIs and rank correlations with "insufficient_sample".
 * - Deterministic Circular Moving-Block Bootstrap (B = 2000, Random(42L)).
 */
object AnalyticsEngine {
    const val MIN_INFERENCE_N = 5
    const val MIN_AR1_PAIRS = 10
    const val BOOTSTRAP_REPLICATES = 2_000
    const val MIN_VALID_BOOTSTRAP = 1_000
    const val BOOTSTRAP_SEED = 42L

    /** R-7 linear interpolation quantile over a non-empty sorted ascending list. */
    fun quantileR7(sorted: List<Double>, p: Double): Double {
        require(sorted.isNotEmpty()) { "Quantile requires at least one observation." }
        val clamped = p.coerceIn(0.0, 1.0)
        if (sorted.size == 1) return sorted[0]
        val h = clamped * (sorted.size - 1)
        val lo = floor(h).toInt()
        val hi = ceil(h).toInt()
        val f = h - lo
        return sorted[lo] + f * (sorted[hi] - sorted[lo])
    }

    /** Exact integer cube-root floor for n >= 1. */
    internal fun floorCubeRoot(n: Int): Int {
        if (n <= 1) return 1
        var r = floor(cbrt(n.toDouble())).toInt().coerceAtLeast(1)
        while ((r + 1).toLong() * (r + 1) * (r + 1) <= n.toLong()) r++
        while (r.toLong() * r * r > n.toLong() && r > 1) r--
        return r
    }

    fun ar1Contiguous(values: List<Double>): Ar1Diagnostics {
        val n = values.size
        if (n < MIN_AR1_PAIRS) {
            return Ar1Diagnostics(nPairs = (n - 1).coerceAtLeast(0), r1 = null, durbinWatson = null, autocorrelationPresent = null, note = "insufficient_sample")
        }
        val mean = values.average()
        val e = values.map { it - mean }
        val denom = e.sumOf { it * it }
        if (denom == 0.0) {
            return Ar1Diagnostics(nPairs = n - 1, r1 = null, durbinWatson = null, autocorrelationPresent = null, note = "zero_variance")
        }
        var numR1 = 0.0
        var numDw = 0.0
        for (t in 1 until n) {
            numR1 += e[t] * e[t - 1]
            val diff = e[t] - e[t - 1]
            numDw += diff * diff
        }
        val r1 = numR1 / denom
        val dw = numDw / denom
        val threshold = 2.0 / sqrt(n.toDouble())
        val present = abs(r1) > threshold || dw < 1.5 || dw > 2.5
        return Ar1Diagnostics(n - 1, r1, dw, present, if (present) "autocorrelation_present" else "ok")
    }

    /** Gap-safe daily AR(1): forms pairs strictly on consecutive civil calendar days (date(t) == date(t-1) + 1). */
    fun ar1Daily(datedValues: List<Pair<LocalDate, Double>>): Ar1Diagnostics {
        val ordered = datedValues.sortedBy { it.first }
        if (ordered.isEmpty()) {
            return Ar1Diagnostics(0, null, null, null, "insufficient_sample")
        }
        val mean = ordered.map { it.second }.average()
        val residuals = ordered.map { it.first to (it.second - mean) }
        val consecutivePairs = mutableListOf<Pair<Double, Double>>()
        for (i in 1 until residuals.size) {
            val prev = residuals[i - 1]
            val curr = residuals[i]
            if (prev.first.plusDays(1) == curr.first) {
                consecutivePairs += prev.second to curr.second
            }
        }
        val m = consecutivePairs.size
        if (m < MIN_AR1_PAIRS) {
            return Ar1Diagnostics(m, null, null, null, "insufficient_sample")
        }
        val isContiguous = m == ordered.size - 1
        val denom = if (isContiguous) {
            residuals.sumOf { it.second * it.second }
        } else {
            0.5 * consecutivePairs.sumOf { (prevE, currE) -> prevE * prevE + currE * currE }
        }
        if (denom == 0.0) {
            return Ar1Diagnostics(m, null, null, null, "zero_variance")
        }
        val numR1 = consecutivePairs.sumOf { (prevE, currE) -> currE * prevE }
        val numDw = consecutivePairs.sumOf { (prevE, currE) -> val diff = currE - prevE; diff * diff }
        val r1 = numR1 / denom
        val dw = numDw / denom
        val k = if (isContiguous) ordered.size else m
        val present = abs(r1) > 2.0 / sqrt(k.toDouble()) || dw < 1.5 || dw > 2.5
        return Ar1Diagnostics(m, r1, dw, present, if (present) "autocorrelation_present" else "ok")
    }

    fun summarize(orderedValues: List<Double>, nMissing: Int = 0): DescriptiveSummary {
        val n = orderedValues.size
        val denom = n + nMissing
        val completeness = if (denom > 0) n.toDouble() / denom.toDouble() else null
        if (n == 0) {
            return DescriptiveSummary(
                n = 0, nMissing = nMissing, completenessRate = completeness,
                median = null, iqr = null, q25 = null, q75 = null,
                min = null, max = null, mean = null, sd = null,
                ciLow = null, ciHigh = null, note = "insufficient_sample",
            )
        }
        val sorted = orderedValues.sorted()
        val q25 = quantileR7(sorted, 0.25)
        val med = quantileR7(sorted, 0.50)
        val q75 = quantileR7(sorted, 0.75)
        val iqr = q75 - q25
        val mean = orderedValues.average()
        val sd = if (n >= 2) {
            val ss = orderedValues.sumOf { val d = it - mean; d * d }
            sqrt(ss / (n - 1))
        } else null

        val notes = mutableListOf<String>()
        if (n < MIN_INFERENCE_N) {
            notes += "insufficient_sample"
            return DescriptiveSummary(n, nMissing, completeness, med, iqr, q25, q75, sorted.first(), sorted.last(), mean, sd, null, null, notes.joinToString(","))
        }
        if (sd == null || sd == 0.0) {
            notes += "zero_variance"
            return DescriptiveSummary(n, nMissing, completeness, med, iqr, q25, q75, sorted.first(), sorted.last(), mean, sd, null, null, notes.joinToString(","))
        }
        if (iqr == 0.0) {
            notes += "zero_iqr_skew"
            return DescriptiveSummary(n, nMissing, completeness, med, iqr, q25, q75, sorted.first(), sorted.last(), mean, sd, null, null, notes.joinToString(","))
        }

        val ar1 = ar1Contiguous(orderedValues)
        val blockLen = if (ar1.autocorrelationPresent == true) {
            notes += "autocorrelation_present"
            val r1Abs = abs(ar1.r1 ?: 0.0)
            maxOf(2, ceil(cbrt(n.toDouble()) * (1.0 + r1Abs)).toInt())
        } else {
            maxOf(1, floorCubeRoot(n))
        }

        val rng = Random(BOOTSTRAP_SEED)
        val reps = DoubleArray(BOOTSTRAP_REPLICATES)
        val buf = DoubleArray(n)
        for (bIdx in 0 until BOOTSTRAP_REPLICATES) {
            var pos = 0
            while (pos < n) {
                val start = rng.nextInt(n)
                var j = 0
                while (j < blockLen && pos < n) {
                    buf[pos++] = orderedValues[(start + j) % n]
                    j++
                }
            }
            buf.sort()
            reps[bIdx] = quantileR7Array(buf, 0.50)
        }
        reps.sort()
        val ciLow = quantileR7Array(reps, 0.025)
        val ciHigh = quantileR7Array(reps, 0.975)
        return DescriptiveSummary(
            n = n, nMissing = nMissing, completenessRate = completeness,
            median = med, iqr = iqr, q25 = q25, q75 = q75,
            min = sorted.first(), max = sorted.last(), mean = mean, sd = sd,
            ciLow = ciLow, ciHigh = ciHigh,
            note = if (notes.isEmpty()) "ok" else notes.joinToString(","),
        )
    }

    private fun quantileR7Array(sorted: DoubleArray, p: Double): Double {
        if (sorted.size == 1) return sorted[0]
        val h = p.coerceIn(0.0, 1.0) * (sorted.size - 1)
        val lo = floor(h).toInt()
        val hi = ceil(h).toInt()
        val f = h - lo
        return sorted[lo] + f * (sorted[hi] - sorted[lo])
    }

    /** Tie-aware Kendall's tau-b; returns null if n < 2 or zero rank variance. */
    fun kendallTauBRaw(xs: List<Double>, ys: List<Double>): Double? {
        val n = minOf(xs.size, ys.size)
        if (n < 2) return null
        var p = 0L
        var q = 0L
        var t = 0L
        var u = 0L
        for (i in 0 until n) {
            for (j in i + 1 until n) {
                val dx = xs[i].compareTo(xs[j])
                val dy = ys[i].compareTo(ys[j])
                when {
                    dx == 0 && dy == 0 -> Unit
                    dx == 0 -> t++
                    dy == 0 -> u++
                    (dx > 0 && dy > 0) || (dx < 0 && dy < 0) -> p++
                    else -> q++
                }
            }
        }
        val denomSq = (p + q + t).toDouble() * (p + q + u).toDouble()
        if (denomSq <= 0.0) return null
        return (p - q).toDouble() / sqrt(denomSq)
    }

    /** Midrank Spearman's rho; returns null if n < 2 or zero rank variance. */
    fun spearmanRhoRaw(xs: List<Double>, ys: List<Double>): Double? {
        val n = minOf(xs.size, ys.size)
        if (n < 2) return null
        val rx = midranks(xs.take(n))
        val ry = midranks(ys.take(n))
        val mx = rx.average()
        val my = ry.average()
        var num = 0.0
        var vx = 0.0
        var vy = 0.0
        for (i in 0 until n) {
            val dx = rx[i] - mx
            val dy = ry[i] - my
            num += dx * dy
            vx += dx * dx
            vy += dy * dy
        }
        val denom = sqrt(vx * vy)
        if (denom == 0.0) return null
        return num / denom
    }

    private fun midranks(values: List<Double>): DoubleArray {
        val n = values.size
        val indexed = values.indices.sortedBy { values[it] }
        val ranks = DoubleArray(n)
        var i = 0
        while (i < n) {
            var j = i
            while (j + 1 < n && values[indexed[j + 1]] == values[indexed[i]]) j++
            val avgRank = (i + j + 2) / 2.0
            for (k in i..j) ranks[indexed[k]] = avgRank
            i = j + 1
        }
        return ranks
    }

    fun correlate(orderedPairs: List<Pair<Double, Double>>): CorrelationResult {
        val n = orderedPairs.size
        if (n < MIN_INFERENCE_N) {
            return CorrelationResult(n, null, null, null, null, "insufficient_sample")
        }
        val xs = orderedPairs.map { it.first }
        val ys = orderedPairs.map { it.second }
        val tau = kendallTauBRaw(xs, ys)
        val rho = spearmanRhoRaw(xs, ys)
        if (tau == null || rho == null) {
            return CorrelationResult(n, null, null, null, null, "zero_variance")
        }
        val notes = mutableListOf<String>()
        val blockLen = if (n >= MIN_AR1_PAIRS) {
            val arX = ar1Contiguous(xs)
            val arY = ar1Contiguous(ys)
            if (arX.autocorrelationPresent == true || arY.autocorrelationPresent == true) {
                notes += "autocorrelation_present"
                val r1Pair = maxOf(abs(arX.r1 ?: 0.0), abs(arY.r1 ?: 0.0))
                maxOf(2, ceil(cbrt(n.toDouble()) * (1.0 + r1Pair)).toInt())
            } else {
                maxOf(1, floorCubeRoot(n))
            }
        } else {
            maxOf(1, floorCubeRoot(n))
        }

        val rng = Random(BOOTSTRAP_SEED)
        val valid = ArrayList<Double>(BOOTSTRAP_REPLICATES)
        val bx = ArrayList<Double>(n)
        val by = ArrayList<Double>(n)
        for (bIdx in 0 until BOOTSTRAP_REPLICATES) {
            bx.clear(); by.clear()
            while (bx.size < n) {
                val start = rng.nextInt(n)
                var j = 0
                while (j < blockLen && bx.size < n) {
                    val pair = orderedPairs[(start + j) % n]
                    bx += pair.first
                    by += pair.second
                    j++
                }
            }
            kendallTauBRaw(bx, by)?.let { valid += it }
        }
        if (valid.size < MIN_VALID_BOOTSTRAP) {
            notes += "bootstrap_degenerate"
            return CorrelationResult(n, tau, rho, null, null, notes.joinToString(","))
        }
        valid.sort()
        val ciLow = quantileR7(valid, 0.025)
        val ciHigh = quantileR7(valid, 0.975)
        return CorrelationResult(n, tau, rho, ciLow, ciHigh, if (notes.isEmpty()) "ok" else notes.joinToString(","))
    }

    fun analyze(
        tasks: List<TaskRecord>,
        categories: List<CategoryRecord>,
        sessions: List<SessionRecord>,
        availableTimeEntries: List<AvailableTimeEntryRecord>,
        dailyCheckins: List<DailyCheckinRecord>,
        experimentConfigs: List<ExperimentConfigRecord>,
        usageWindows: List<UsageWindowRecord>,
        usageIntervals: List<UsageIntervalRecord>,
        usageSource: UsageSourceRecord?,
        firstDate: LocalDate,
        lastDate: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
        excludedUsagePackages: Set<String> = emptySet(),
    ): AnalyticsReport {
        val taskById = tasks.associateBy { it.id }
        val categoryById = categories.associateBy { it.id }
        val checkinsByDate = dailyCheckins.associateBy { it.date }
        val budgetByDate = availableTimeEntries
            .filter { runCatching { LocalDate.parse(it.date) }.getOrNull()?.let { d -> d in firstDate..lastDate } == true }
            .groupBy { it.date }
            .mapValues { (_, list) -> list.sumOf { it.availableMinutes } }

        // Completed/ended focus sessions in chronological order within [firstDate, lastDate]
        val closedFocus = sessions
            .filter { it.kind == SessionKind.FOCUS && it.activeDurationMs != null && it.activeSlot == null }
            .map { s -> Instant.ofEpochMilli(s.startedAtMs).atZone(zone).toLocalDate() to s }
            .filter { (d, _) -> d in firstDate..lastDate }
            .sortedWith(compareBy<Pair<LocalDate, SessionRecord>> { it.second.startedAtMs }.thenBy { it.second.id })

        val orderedSessions = closedFocus.map { it.second }
        val totalSessions = orderedSessions.size
        val allDates = generateSequence(firstDate) { if (it < lastDate) it.plusDays(1) else null }.toList()

        // 1. Time Allocation
        val totalActiveMin = if (orderedSessions.isEmpty()) null else orderedSessions.sumOf { (it.activeDurationMs ?: 0L) / 60_000.0 }
        val sessionsByDate = closedFocus.groupBy({ it.first }, { it.second })
        val recordedDayTotals = allDates.mapNotNull { d ->
            val list = sessionsByDate[d].orEmpty()
            if (list.isEmpty()) null else d to list.sumOf { (it.activeDurationMs ?: 0L) / 60_000.0 }
        }
        val restOrIllnessDates = allDates.filter { d ->
            val status = checkinsByDate[d.toString()]?.status
            status == DailyCheckinStatus.REST_DAY || status == DailyCheckinStatus.ILLNESS_DAY
        }.toSet()
        val unloggedDays = allDates.count { d -> sessionsByDate[d].isNullOrEmpty() && d !in restOrIllnessDates }

        fun buildAllocations(grouped: Map<Pair<String, String>, List<SessionRecord>>): List<LabeledAllocation> {
            val total = totalActiveMin ?: return emptyList()
            return grouped.map { (keyLabel, list) ->
                val mins = list.sumOf { (it.activeDurationMs ?: 0L) / 60_000.0 }
                LabeledAllocation(
                    key = keyLabel.first,
                    label = keyLabel.second,
                    totalMinutes = mins,
                    sessionCount = list.size,
                    share = if (total > 0.0) mins / total else 0.0,
                )
            }.sortedWith(compareByDescending<LabeledAllocation> { it.totalMinutes }.thenBy { it.label })
        }

        val byCategory = buildAllocations(
            orderedSessions.groupBy { s ->
                val catId = taskById[s.taskId]?.categoryId
                val label = catId?.let { categoryById[it]?.name } ?: "Uncategorized"
                (catId ?: "uncategorized") to label
            },
        )
        val byPriority = buildAllocations(
            orderedSessions.groupBy { s ->
                val p = TaskPriority.fromValue(taskById[s.taskId]?.priority ?: TaskPriority.MEDIUM.value)
                p.name to p.name.lowercase().replaceFirstChar { it.uppercase() }
            },
        )
        val byGoalPillar = buildAllocations(
            orderedSessions.groupBy { s ->
                val tag = s.hybridGoalTag
                (tag?.name ?: "UNSPECIFIED") to (tag?.name?.lowercase()?.replace('_', ' ')?.replaceFirstChar { it.uppercase() } ?: "Not recorded")
            },
        )
        val byTask = buildAllocations(
            orderedSessions.groupBy { s ->
                s.taskId to (taskById[s.taskId]?.name ?: "Removed task")
            },
        )
        val timeAllocation = TimeAllocationDimension(
            totalActiveMinutes = totalActiveMin,
            dailyActiveMinutes = summarize(recordedDayTotals.map { it.second }, nMissing = unloggedDays),
            byCategory = byCategory,
            byPriority = byPriority,
            byGoalPillar = byGoalPillar,
            byTask = byTask,
        )

        // 2. Task Duration Distributions
        val activeMinsList = orderedSessions.map { (it.activeDurationMs ?: 0L) / 60_000.0 }
        val durationDistributions = DurationDistributionsDimension(
            overallMinutes = summarize(activeMinsList, nMissing = 0),
            byTask = orderedSessions.groupBy { it.taskId }.mapValues { (_, list) ->
                summarize(list.map { (it.activeDurationMs ?: 0L) / 60_000.0 })
            },
            byTimingMode = TimingMode.entries.associateWith { mode ->
                summarize(orderedSessions.filter { it.timingMode == mode }.map { (it.activeDurationMs ?: 0L) / 60_000.0 })
            },
        )

        // 3. Planned vs Actual Time (RQ1)
        val pairedExpected = orderedSessions.filter { it.expectedDurationMs != null && it.expectedDurationMs > 0L }
        val expectedMissing = totalSessions - pairedExpected.size
        val signedErrors = pairedExpected.map { ((it.activeDurationMs ?: 0L) - it.expectedDurationMs!!) / 60_000.0 }
        val absErrors = signedErrors.map(::abs)
        val ratios = pairedExpected.map { (it.activeDurationMs ?: 0L).toDouble() / it.expectedDurationMs!!.toDouble() }
        val plannedByDiff = (1..5).associateWith { diff ->
            val group = pairedExpected.filter { it.difficultyRating == diff }
            summarize(group.map { ((it.activeDurationMs ?: 0L) - it.expectedDurationMs!!) / 60_000.0 })
        }
        val plannedVsActual = PlannedVsActualDimension(
            signedErrorMinutes = summarize(signedErrors, nMissing = expectedMissing),
            absoluteErrorMinutes = summarize(absErrors, nMissing = expectedMissing),
            ratioActualToExpected = summarize(ratios, nMissing = expectedMissing),
            byDifficulty = plannedByDiff,
        )

        // 7. Phone-Usage Exposure (computed early so Dimension 4 can correlate focus vs exposure)
        val exposures = orderedSessions.map { s ->
            val end = s.endedAtMs ?: (s.startedAtMs + (s.activeDurationMs ?: 0L))
            s to UsageCorrelation.correlateSession(s.startedAtMs, end, usageWindows, usageIntervals, usageSource, excludedUsagePackages)
        }
        val coverageCounts = ExposureCoverage.entries.associateWith { cov -> exposures.count { it.second.coverageStatus == cov } }
        val validExposures = exposures.mapNotNull { (_, res) -> res.exposureMs?.let { it / 60_000.0 } }
        val missingExposures = exposures.size - validExposures.size
        val validPickups = exposures.mapNotNull { (_, res) -> res.pickupOrSwitchCount?.toDouble() }
        val focusByExposureStratum = mapOf(
            "Zero (0m)" to summarize(exposures.filter { it.second.coverageStatus == ExposureCoverage.VERIFIED_COMPLETE && it.second.exposureMs == 0L }.mapNotNull { it.first.focusRating?.toDouble() }),
            "Low (>0–5m)" to summarize(exposures.filter { val ms = it.second.exposureMs; ms != null && ms > 0L && ms <= 300_000L }.mapNotNull { it.first.focusRating?.toDouble() }),
            "High (>5m)" to summarize(exposures.filter { val ms = it.second.exposureMs; ms != null && ms > 300_000L }.mapNotNull { it.first.focusRating?.toDouble() }),
        )
        val pkgTotals = linkedMapOf<String, Double>()
        val pkgCounts = linkedMapOf<String, Int>()
        for ((_, res) in exposures) {
            for ((pkg, ms) in res.topPackages) {
                pkgTotals[pkg] = (pkgTotals[pkg] ?: 0.0) + ms / 60_000.0
                pkgCounts[pkg] = (pkgCounts[pkg] ?: 0) + 1
            }
        }
        val totalPkgMin = pkgTotals.values.sum()
        val topPackages = pkgTotals.entries.map { (pkg, mins) ->
            LabeledAllocation(pkg, pkg, mins, pkgCounts[pkg] ?: 0, if (totalPkgMin > 0.0) mins / totalPkgMin else 0.0)
        }.sortedWith(compareByDescending<LabeledAllocation> { it.totalMinutes }.thenBy { it.label })

        val phoneExposure = PhoneExposureDimension(
            exposureMinutes = summarize(validExposures, nMissing = missingExposures),
            pickupOrSwitchCount = summarize(validPickups, nMissing = exposures.size - validPickups.size),
            coverageCounts = coverageCounts,
            focusByExposureStratum = focusByExposureStratum,
            topPackages = topPackages,
        )

        // 4. Focus & Difficulty
        val focusValues = orderedSessions.mapNotNull { it.focusRating?.toDouble() }
        val diffValues = orderedSessions.mapNotNull { it.difficultyRating?.toDouble() }
        val focusAndDifficulty = FocusDifficultyDimension(
            focusSummary = summarize(focusValues, nMissing = totalSessions - focusValues.size),
            difficultySummary = summarize(diffValues, nMissing = totalSessions - diffValues.size),
            focusCounts = (1..5).associateWith { r -> orderedSessions.count { it.focusRating == r } },
            difficultyCounts = (1..5).associateWith { r -> orderedSessions.count { it.difficultyRating == r } },
            focusVsInterruptions = correlate(orderedSessions.mapNotNull { s ->
                if (s.focusRating != null && s.interruptionCount != null) s.interruptionCount.toDouble() to s.focusRating.toDouble() else null
            }),
            focusVsBreaks = correlate(orderedSessions.mapNotNull { s ->
                if (s.focusRating != null && s.breakDurationMs != null) (s.breakDurationMs / 60_000.0) to s.focusRating.toDouble() else null
            }),
            focusVsExposure = correlate(exposures.mapNotNull { (s, res) ->
                if (s.focusRating != null && res.exposureMs != null) (res.exposureMs / 60_000.0) to s.focusRating.toDouble() else null
            }),
        )

        // 5. Starting Energy & Energy Delta
        val startEnergyVals = orderedSessions.mapNotNull { it.startingEnergy?.toDouble() }
        val endEnergyVals = orderedSessions.mapNotNull { it.endingEnergy?.toDouble() }
        val deltaVals = orderedSessions.mapNotNull { s ->
            if (s.startingEnergy != null && s.endingEnergy != null) (s.endingEnergy - s.startingEnergy).toDouble() else null
        }
        val energy = EnergyDimension(
            startingEnergy = summarize(startEnergyVals, nMissing = totalSessions - startEnergyVals.size),
            endingEnergy = summarize(endEnergyVals, nMissing = totalSessions - endEnergyVals.size),
            energyDelta = summarize(deltaVals, nMissing = totalSessions - deltaVals.size),
            focusByStartingEnergyStratum = mapOf(
                "Low (1–2)" to summarize(orderedSessions.filter { it.startingEnergy in 1..2 }.mapNotNull { it.focusRating?.toDouble() }),
                "Mid (3)" to summarize(orderedSessions.filter { it.startingEnergy == 3 }.mapNotNull { it.focusRating?.toDouble() }),
                "High (4–5)" to summarize(orderedSessions.filter { it.startingEnergy in 4..5 }.mapNotNull { it.focusRating?.toDouble() }),
            ),
        )

        // 6. Task Outcomes
        val outcomeCounts = SessionOutcome.entries.associateWith { o -> orderedSessions.count { it.outcome == o } }
        val recordedOutcomes = outcomeCounts.values.sum()
        val outcomes = OutcomesDimension(
            counts = outcomeCounts,
            proportions = SessionOutcome.entries.associateWith { o ->
                if (recordedOutcomes > 0) (outcomeCounts[o] ?: 0).toDouble() / recordedOutcomes.toDouble() else 0.0
            },
            recordedCount = recordedOutcomes,
            missingCount = totalSessions - recordedOutcomes,
            sessionsPerTask = orderedSessions.groupingBy { it.taskId }.eachCount(),
        )

        // 8. Opportunity Cost
        val utilizationRatios = mutableListOf<Double>()
        var totalBudgetMin = 0L
        var daysWithBudget = 0
        for (d in allDates) {
            val budget = budgetByDate[d.toString()]
            if (budget != null && budget > 0) {
                daysWithBudget++
                totalBudgetMin += budget
                val loggedMin = sessionsByDate[d]?.sumOf { (it.activeDurationMs ?: 0L) / 60_000.0 }
                if (loggedMin != null) utilizationRatios += loggedMin / budget.toDouble()
            }
        }
        val dailyUsageMins = if (usageSource != null && usageSource.enabled && !usageSource.awaitingAccess) {
            allDates.mapNotNull { d ->
                val dayStart = d.atStartOfDay(zone).toInstant().toEpochMilli()
                val dayEnd = d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                val dayWins = usageWindows.filter { it.deviceId == usageSource.deviceId && it.effectiveEndMs > dayStart && it.effectiveStartMs < dayEnd }
                if (dayWins.isEmpty()) null else {
                    val dayIntervals = usageIntervals.filter { it.deviceId == usageSource.deviceId && it.endMs > dayStart && it.startMs < dayEnd && it.packageName !in excludedUsagePackages }
                    unionDuration(dayIntervals.map { UsageRange(it.startMs, it.endMs) }, UsageRange(dayStart, dayEnd)) / 60_000.0
                }
            }
        } else emptyList()
        val opportunityCost = OpportunityCostDimension(
            totalAvailableMinutes = if (daysWithBudget > 0) totalBudgetMin else null,
            totalLoggedActiveMinutes = totalActiveMin,
            utilizationRatio = summarize(utilizationRatios, nMissing = allDates.size - utilizationRatios.size),
            daysWithBudget = daysWithBudget,
            daysMissingBudget = allDates.size - daysWithBudget,
            dailyForegroundUsageMinutes = summarize(dailyUsageMins, nMissing = allDates.size - dailyUsageMins.size),
        )

        // 9. Weekly & Monthly Patterns
        val calendarPoints = allDates.map { d ->
            val list = sessionsByDate[d].orEmpty()
            val checkin = checkinsByDate[d.toString()]?.status
            val status = when {
                list.isNotEmpty() -> DayCellStatus.RECORDED
                checkin == DailyCheckinStatus.REST_DAY -> DayCellStatus.REST_DAY
                checkin == DailyCheckinStatus.ILLNESS_DAY -> DayCellStatus.ILLNESS_DAY
                else -> DayCellStatus.UNLOGGED
            }
            CalendarDayPoint(
                date = d,
                status = status,
                activeMinutes = if (list.isEmpty()) null else list.sumOf { (it.activeDurationMs ?: 0L) / 60_000.0 },
                sessionCount = list.size,
                availableMinutes = budgetByDate[d.toString()],
            )
        }
        val weekdayVals = recordedDayTotals.filter { it.first.dayOfWeek != DayOfWeek.SATURDAY && it.first.dayOfWeek != DayOfWeek.SUNDAY }.map { it.second }
        val weekendVals = recordedDayTotals.filter { it.first.dayOfWeek == DayOfWeek.SATURDAY || it.first.dayOfWeek == DayOfWeek.SUNDAY }.map { it.second }
        val temporalPatterns = TemporalPatternsDimension(
            weekdayActiveMinutes = summarize(weekdayVals),
            weekendActiveMinutes = summarize(weekendVals),
            dailyAr1 = ar1Daily(recordedDayTotals),
            days = calendarPoints,
            restDayCount = calendarPoints.count { it.status == DayCellStatus.REST_DAY },
            illnessDayCount = calendarPoints.count { it.status == DayCellStatus.ILLNESS_DAY },
            unloggedDayCount = calendarPoints.count { it.status == DayCellStatus.UNLOGGED },
        )

        // 10. Data Completeness & 30+14d Experiment Adequacy
        fun rate(nonNull: Int): Double? = if (totalSessions > 0) nonNull.toDouble() / totalSessions.toDouble() else null
        val fieldCompleteness = linkedMapOf(
            "Expected duration" to rate(pairedExpected.size),
            "Difficulty" to rate(diffValues.size),
            "Focus" to rate(focusValues.size),
            "Starting energy" to rate(startEnergyVals.size),
            "Ending energy" to rate(endEnergyVals.size),
            "Outcome" to rate(recordedOutcomes),
            "Goal pillar" to rate(orderedSessions.count { it.hybridGoalTag != null }),
            "Phone exposure" to rate(validExposures.size),
        )
        val activeConfig = experimentConfigs.lastOrNull { it.status == ExperimentStatus.ACTIVE } ?: experimentConfigs.lastOrNull()
        val adequacy = evaluateExperimentAdequacy(activeConfig, sessions, usageWindows, usageIntervals, usageSource, lastDate, zone, excludedUsagePackages)
        val activeDays = recordedDayTotals.size
        val dataCompleteness = DataCompletenessDimension(
            totalDaysInWindow = allDates.size,
            activeDaysCount = activeDays,
            activeDayRate = if (allDates.isNotEmpty()) activeDays.toDouble() / allDates.size.toDouble() else null,
            fieldCompleteness = fieldCompleteness,
            experimentAdequacy = adequacy,
        )

        return AnalyticsReport(
            firstDate = firstDate,
            lastDate = lastDate,
            sessionCount = totalSessions,
            timeAllocation = timeAllocation,
            durationDistributions = durationDistributions,
            plannedVsActual = plannedVsActual,
            focusAndDifficulty = focusAndDifficulty,
            energy = energy,
            outcomes = outcomes,
            phoneExposure = phoneExposure,
            opportunityCost = opportunityCost,
            temporalPatterns = temporalPatterns,
            dataCompleteness = dataCompleteness,
        )
    }

    private fun evaluateExperimentAdequacy(
        config: ExperimentConfigRecord?,
        allSessions: List<SessionRecord>,
        usageWindows: List<UsageWindowRecord>,
        usageIntervals: List<UsageIntervalRecord>,
        usageSource: UsageSourceRecord?,
        today: LocalDate,
        zone: ZoneId,
        excludedPackages: Set<String>,
    ): ExperimentAdequacyStatus {
        if (config == null) {
            return ExperimentAdequacyStatus(
                config = null, elapsedDays = 0, targetDays = 30,
                activeLoggedDays = 0, totalStudySessions = 0, pairedForecastSessions = 0, verifiedExposureSessions = 0,
                meetsA1ActiveDays = false, meetsA2Sessions = false, meetsA3PairedForecasts = false, meetsA4Telemetry = false,
                recommendsExtension = false, reactivityDays1To5MedianMin = null, reactivityDays6PlusMedianMin = null,
                summaryNote = "No 30-day observational window started yet.",
            )
        }
        val start = LocalDate.parse(config.startDate)
        val targetDays = config.primaryDays + config.extensionCount * 14
        val elapsed = (ChronoUnit.DAYS.between(start, today).toInt() + 1).coerceAtLeast(0)
        val studySessions = allSessions
            .filter { it.kind == SessionKind.FOCUS && it.activeDurationMs != null && it.activeSlot == null }
            .map { Instant.ofEpochMilli(it.startedAtMs).atZone(zone).toLocalDate() to it }
            .filter { (d, _) -> !d.isBefore(start) && !d.isAfter(today) }

        val activeDays = studySessions.map { it.first }.distinct().size
        val pairedForecasts = studySessions.count { it.second.expectedDurationMs != null }
        val verifiedExposure = studySessions.count { (_, s) ->
            val end = s.endedAtMs ?: (s.startedAtMs + (s.activeDurationMs ?: 0L))
            UsageCorrelation.correlateSession(s.startedAtMs, end, usageWindows, usageIntervals, usageSource, excludedPackages).coverageStatus == ExposureCoverage.VERIFIED_COMPLETE
        }
        val meetsA1 = activeDays >= 20
        val meetsA2 = studySessions.size >= 40
        val meetsA3 = pairedForecasts >= 25
        val meetsA4 = config.hardwareMode == ExperimentHardwareMode.HARDWARE_BLOCKED || verifiedExposure >= 25
        val allMet = meetsA1 && meetsA2 && meetsA3 && meetsA4
        val recommendsExt = config.status == ExperimentStatus.ACTIVE && elapsed >= targetDays && !allMet && config.extensionCount < 3

        val early = studySessions.filter { ChronoUnit.DAYS.between(start, it.first) in 0L..4L }.map { (it.second.activeDurationMs ?: 0L) / 60_000.0 }.sorted()
        val later = studySessions.filter { ChronoUnit.DAYS.between(start, it.first) >= 5L }.map { (it.second.activeDurationMs ?: 0L) / 60_000.0 }.sorted()
        val earlyMed = if (early.isNotEmpty()) quantileR7(early, 0.5) else null
        val laterMed = if (later.isNotEmpty()) quantileR7(later, 0.5) else null

        val note = when {
            allMet -> "All A1–A4 sample adequacy thresholds met."
            recommendsExt -> "Window reached day $elapsed/$targetDays with insufficient sample; eligible for +14-day extension."
            else -> "Day $elapsed of $targetDays ($activeDays active days, ${studySessions.size} sessions)."
        }
        return ExperimentAdequacyStatus(
            config = config, elapsedDays = elapsed, targetDays = targetDays,
            activeLoggedDays = activeDays, totalStudySessions = studySessions.size,
            pairedForecastSessions = pairedForecasts, verifiedExposureSessions = verifiedExposure,
            meetsA1ActiveDays = meetsA1, meetsA2Sessions = meetsA2, meetsA3PairedForecasts = meetsA3, meetsA4Telemetry = meetsA4,
            recommendsExtension = recommendsExt,
            reactivityDays1To5MedianMin = earlyMed,
            reactivityDays6PlusMedianMin = laterMed,
            summaryNote = note,
        )
    }
}
