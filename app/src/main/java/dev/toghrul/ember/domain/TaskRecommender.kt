package dev.toghrul.ember.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs

data class RecommendationFactor(
    val signal: String,
    val contribution: Double,
    val detail: String,
)

data class TaskRecommendation(
    val task: TaskRecord,
    val rankScore: Double,
    val historicalSessionCount: Int,
    val medianDurationMinutes: Int?,
    val insufficientHistory: Boolean,
    val factors: List<RecommendationFactor>,
    val rationale: String,
)

/**
 * Transparent 6-signal next-task recommender (Sprint S7).
 * Uses: (1) available time fit, (2) priority, (3) due date urgency,
 * (4) historical duration median, (5) current energy alignment, (6) previous performance/outcomes.
 * Never fabricates productivity scores; marks `insufficientHistory = true` when a task has n < 2 prior sessions.
 */
object TaskRecommender {
    fun recommend(
        tasks: List<TaskRecord>,
        sessions: List<SessionRecord>,
        preferences: List<TaskPreferencesRecord>,
        availableMinutes: Int,
        currentEnergy: Int?,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<TaskRecommendation> {
        require(availableMinutes > 0) { "Available time must be positive." }
        currentEnergy?.let(::validateRating)

        val activeTasks = tasks.filter { !it.archived && !it.externalDeleted && !it.externalHidden }
        val prefsByTask = preferences.associateBy { it.taskId }
        val closedFocusByTask = sessions
            .filter { it.kind == SessionKind.FOCUS && it.activeDurationMs != null && it.activeSlot == null }
            .groupBy { it.taskId }

        return activeTasks.map { task ->
            val history = closedFocusByTask[task.id].orEmpty().sortedBy { it.startedAtMs }
            val n = history.size
            val insufficient = n < 2
            val durationsMin = history.map { (it.activeDurationMs ?: 0L) / 60_000.0 }.sorted()
            val medianDurMin = if (durationsMin.isNotEmpty()) AnalyticsEngine.quantileR7(durationsMin, 0.5).toInt().coerceAtLeast(1) else null
            val referenceDurMin = medianDurMin ?: prefsByTask[task.id]?.focusMinutes

            val factors = mutableListOf<RecommendationFactor>()

            // Signal 1 & 4: Available time fit against historical median (or preference fallback)
            val fitContribution = when {
                referenceDurMin == null -> 0.5
                referenceDurMin <= availableMinutes -> {
                    val ratio = referenceDurMin.toDouble() / availableMinutes.toDouble()
                    // Best fit when task uses 40%–100% of available slot without overflowing
                    (1.5 + ratio * 1.5).coerceAtMost(3.0)
                }
                else -> {
                    val overflow = (referenceDurMin - availableMinutes).toDouble() / availableMinutes.toDouble()
                    (0.8 - overflow).coerceAtLeast(-2.0)
                }
            }
            val fitDetail = when {
                medianDurMin != null && medianDurMin <= availableMinutes -> "Fits ${availableMinutes}m window (median ${medianDurMin}m, n=$n)"
                medianDurMin != null -> "Typically takes ${medianDurMin}m vs ${availableMinutes}m available (n=$n)"
                referenceDurMin != null -> "No session history yet (n=$n); target ${referenceDurMin}m"
                else -> "No prior duration history (n=0)"
            }
            factors += RecommendationFactor("Available time & duration", fitContribution, fitDetail)

            // Signal 2: Priority (1=LOW .. 4=URGENT)
            val priorityEnum = TaskPriority.fromValue(task.priority)
            val priorityContribution = when (priorityEnum) {
                TaskPriority.URGENT -> 3.0
                TaskPriority.HIGH -> 2.0
                TaskPriority.MEDIUM -> 1.0
                TaskPriority.LOW -> 0.25
            }
            factors += RecommendationFactor("Priority", priorityContribution, "${priorityEnum.name.lowercase().replaceFirstChar { it.uppercase() }} priority")

            // Signal 3: Due date urgency
            val parsedDue = task.dueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val (dueContribution, dueDetail) = if (parsedDue == null) {
                0.0 to "No due date"
            } else {
                val daysUntil = ChronoUnit.DAYS.between(today, parsedDue)
                when {
                    daysUntil < 0 -> 3.5 to "Overdue by ${abs(daysUntil)}d (${task.dueDate})"
                    daysUntil == 0L -> 3.0 to "Due today (${task.dueDate})"
                    daysUntil <= 2L -> 2.0 to "Due in ${daysUntil}d (${task.dueDate})"
                    daysUntil <= 7L -> 1.0 to "Due in ${daysUntil}d (${task.dueDate})"
                    else -> 0.25 to "Due ${task.dueDate}"
                }
            }
            factors += RecommendationFactor("Due date", dueContribution, dueDetail)

            // Signal 5: Current energy alignment with historical task difficulty & energy-matched focus
            val diffRatings = history.mapNotNull { it.difficultyRating?.toDouble() }.sorted()
            val medianDiff = if (diffRatings.isNotEmpty()) AnalyticsEngine.quantileR7(diffRatings, 0.5) else null
            val (energyContribution, energyDetail) = when {
                currentEnergy == null -> 0.0 to "Current energy not recorded"
                medianDiff == null -> 0.0 to "No prior difficulty history for energy match"
                else -> {
                    val similarEnergyFocus = history
                        .filter { it.startingEnergy != null && abs(it.startingEnergy - currentEnergy) <= 1 && it.focusRating != null }
                        .map { it.focusRating!!.toDouble() }
                        .sorted()
                    if (similarEnergyFocus.size >= 2) {
                        val medFocus = AnalyticsEngine.quantileR7(similarEnergyFocus, 0.5)
                        val score = ((medFocus - 2.5) * 0.8).coerceIn(-1.5, 2.0)
                        score to "At energy ~$currentEnergy, prior median focus was ${"%.1f".format(medFocus)} (n=${similarEnergyFocus.size})"
                    } else {
                        // Align high energy with harder tasks and low energy with lighter tasks
                        val gap = abs(currentEnergy.toDouble() - medianDiff)
                        val score = (1.5 - gap * 0.5).coerceIn(-1.0, 1.5)
                        score to "Energy $currentEnergy vs median difficulty ${"%.1f".format(medianDiff)}"
                    }
                }
            }
            factors += RecommendationFactor("Energy alignment", energyContribution, energyDetail)

            // Signal 6: Previous performance (recent outcomes & stall recency)
            val recent = history.takeLast(3)
            val lastOutcome = recent.lastOrNull()?.outcome
            val lastDay = recent.lastOrNull()?.let { Instant.ofEpochMilli(it.startedAtMs).atZone(zone).toLocalDate() }
            val (perfContribution, perfDetail) = when {
                recent.isEmpty() -> 0.2 to "No prior sessions recorded"
                lastOutcome == SessionOutcome.BLOCKED -> 0.9 to "Last session was blocked — good candidate to unblock"
                lastOutcome == SessionOutcome.PAUSED_FOR_LATER -> 1.1 to "Paused for later — ready to resume"
                lastOutcome == SessionOutcome.PROGRESSED -> {
                    val staleDays = lastDay?.let { ChronoUnit.DAYS.between(it, today) } ?: 0L
                    if (staleDays >= 3) 0.8 to "Progressed ${staleDays}d ago — keep momentum"
                    else 0.5 to "Recent steady progress"
                }
                lastOutcome == SessionOutcome.ABANDONED -> -0.3 to "Last session abandoned — consider a smaller slice"
                lastOutcome == SessionOutcome.COMPLETED_TASK -> -0.5 to "Recent session marked task outcome completed"
                else -> 0.2 to "Prior sessions recorded without outcome tag"
            }
            factors += RecommendationFactor("Previous performance", perfContribution, perfDetail)

            val total = factors.sumOf { it.contribution }
            val rationale = buildString {
                append(factors.filter { it.contribution != 0.0 || it.signal == "Available time & duration" }
                    .sortedByDescending { abs(it.contribution) }
                    .take(3)
                    .joinToString(" · ") { it.detail })
                if (insufficient) append(" · Limited history (n=$n < 2)")
            }

            TaskRecommendation(
                task = task,
                rankScore = total,
                historicalSessionCount = n,
                medianDurationMinutes = medianDurMin,
                insufficientHistory = insufficient,
                factors = factors,
                rationale = rationale,
            )
        }.sortedWith(compareByDescending<TaskRecommendation> { it.rankScore }.thenByDescending { it.task.priority }.thenBy { it.task.name.lowercase() })
    }
}
