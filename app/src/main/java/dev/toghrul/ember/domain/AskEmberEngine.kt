package dev.toghrul.ember.domain

import dev.toghrul.ember.data.EmberState
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class AskEmberAnswer(
    val question: String,
    val answer: String,
    val rangeLabel: String,
    val sourceLabel: String,
    val sampleSize: Int?,
    val limitation: String? = null,
    val supported: Boolean = true,
)

/**
 * Deterministic, local-first Q&A over Ember's real Room records.
 * Zero network calls, zero remote LLM, zero fabricated figures, strict NULL != 0 handling.
 */
object AskEmberEngine {
    val exampleQuestions: List<String> = listOf(
        "How much active focus time did I record this week?",
        "How many focus sessions did I complete today?",
        "Which task used the most recorded time this week?",
        "Which tasks are overdue?",
        "What is my median focus and energy this month?",
        "Show my session history for the last 7 days",
        "How much phone usage did I record today?",
    )

    private val dayFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

    fun answer(
        rawQuestion: String,
        state: EmberState,
        now: ClockReading,
        zone: ZoneId = ZoneId.systemDefault(),
        usageDay: UsageDayData? = null,
        usageAccess: UsageAccess = UsageAccess.OFF,
    ): AskEmberAnswer {
        val question = rawQuestion.trim()
        if (question.isEmpty()) {
            return AskEmberAnswer(
                question = "",
                answer = "Type a question or tap one of the examples below.",
                rangeLabel = dayFmt.format(state.today),
                sourceLabel = "Local Ember database",
                sampleSize = null,
                supported = false,
            )
        }
        val q = question.lowercase(Locale.ROOT)
        val (first, last, rangeName) = parseDateRange(q, state.today)
        val rangeLabel = if (first == last) "$rangeName (${dayFmt.format(first)})" else "$rangeName (${dayFmt.format(first)} – ${dayFmt.format(last)})"

        // 1. Phone usage intent
        if ("phone" in q || "screen" in q || "usage" in q || "distract" in q) {
            return answerUsage(question, rangeLabel, usageDay, usageAccess)
        }

        // 2. Overdue tasks
        if ("overdue" in q || ("due" in q && "task" in q)) {
            val open = state.tasks.filter { !it.archived }
            val overdue = open.filter { t ->
                val d = t.dueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                d != null && d.isBefore(state.today)
            }.sortedBy { it.dueDate }
            val text = if (overdue.isEmpty()) {
                "No overdue active tasks with a due date before ${dayFmt.format(state.today)}."
            } else {
                "Overdue tasks (${overdue.size}): " + overdue.take(8).joinToString("; ") { "${it.name} (due ${it.dueDate})" }
            }
            return AskEmberAnswer(question, text, "As of ${dayFmt.format(state.today)}", "tasks table", open.size)
        }

        // 3. Open / completed tasks
        if (("open" in q || "how many task" in q || "active task" in q) && "session" !in q) {
            val open = state.tasks.filter { !it.archived }
            return AskEmberAnswer(
                question = question,
                answer = "You have ${open.size} active tasks (${state.tasks.count { it.archived }} archived).",
                rangeLabel = "Current",
                sourceLabel = "tasks table",
                sampleSize = open.size,
            )
        }
        if ("complete" in q && "task" in q && "session" !in q) {
            val doneIds = state.completions.filter { c ->
                val d = runCatching { LocalDate.parse(c.date) }.getOrNull()
                d != null && d in first..last
            }
            val names = doneIds.mapNotNull { c -> state.tasks.firstOrNull { it.id == c.taskId }?.name }.distinct()
            val text = if (names.isEmpty()) "No task completions recorded in $rangeLabel."
            else "Completed (${doneIds.size} check-ins): ${names.take(10).joinToString(", ")}."
            return AskEmberAnswer(question, text, rangeLabel, "completions table", doneIds.size)
        }

        // 4. Time allocation (top task / category)
        if ("most" in q || "top task" in q || "allocation" in q || "spent" in q || "category" in q) {
            val rec = recordedTime(state.sessions, first, last, zone, now)
            if (rec.sessions == 0 || rec.activeMs == null) {
                return AskEmberAnswer(question, "Not recorded: no focus sessions found in this window.", rangeLabel, "sessions table", 0)
            }
            if ("category" in q) {
                val taskMap = state.tasks.associateBy { it.id }
                val catMap = state.categories.associateBy { it.id }
                val byCat = rec.byTask.groupBy { (taskId, _) ->
                    taskMap[taskId]?.categoryId?.let { catMap[it]?.name } ?: "Uncategorized"
                }.map { (cat, pairs) -> cat to pairs.sumOf { it.second } }.sortedByDescending { it.second }
                val top = byCat.first()
                return AskEmberAnswer(
                    question = question,
                    answer = "Top category: ${top.first} (${formatDuration(top.second)} of ${formatDuration(rec.activeMs)} total). " +
                        byCat.drop(1).take(3).joinToString(", ") { "${it.first}: ${formatDuration(it.second)}" },
                    rangeLabel = rangeLabel,
                    sourceLabel = "sessions + tasks + categories",
                    sampleSize = rec.sessions,
                )
            }
            val top = rec.byTask.first()
            val topName = state.tasks.firstOrNull { it.id == top.first }?.name ?: "Removed task"
            return AskEmberAnswer(
                question = question,
                answer = "Most recorded time: $topName (${formatDuration(top.second)} out of ${formatDuration(rec.activeMs)} total).",
                rangeLabel = rangeLabel,
                sourceLabel = "sessions + tasks",
                sampleSize = rec.sessions,
            )
        }

        // 5. Session history list
        if ("history" in q || "recent" in q || "list" in q || "show" in q) {
            val matching = state.sessions
                .filter { it.kind == SessionKind.FOCUS }
                .filter { Instant.ofEpochMilli(it.startedAtMs).atZone(zone).toLocalDate() in first..last }
                .sortedByDescending { it.startedAtMs }
            if (matching.isEmpty()) {
                return AskEmberAnswer(question, "No focus sessions recorded in this window.", rangeLabel, "sessions table", 0)
            }
            val lines = matching.take(6).joinToString("\n") { s ->
                val d = Instant.ofEpochMilli(s.startedAtMs).atZone(zone).toLocalDate()
                val name = state.tasks.firstOrNull { it.id == s.taskId }?.name ?: "Task"
                val dur = formatDuration(elapsedMillis(s, now))
                "• ${dayFmt.format(d)} — $name ($dur, ${s.status.name.lowercase()})"
            }
            return AskEmberAnswer(
                question = question,
                answer = "Found ${matching.size} focus sessions:\n$lines",
                rangeLabel = rangeLabel,
                sourceLabel = "sessions table",
                sampleSize = matching.size,
            )
        }

        // 6. Focus / Energy / Difficulty / Planned vs Actual descriptive ratings
        if ("focus" in q && ("rating" in q || "median" in q || "average" in q || "energy" in q || "difficulty" in q)) {
            val matching = state.sessions
                .filter { it.kind == SessionKind.FOCUS && it.activeDurationMs != null && it.activeSlot == null }
                .filter { Instant.ofEpochMilli(it.startedAtMs).atZone(zone).toLocalDate() in first..last }
                .sortedBy { it.startedAtMs }
            val focusVals = matching.mapNotNull { it.focusRating?.toDouble() }
            val energyVals = matching.mapNotNull { it.startingEnergy?.toDouble() }
            val diffVals = matching.mapNotNull { it.difficultyRating?.toDouble() }
            val fSum = AnalyticsEngine.summarize(focusVals, matching.size - focusVals.size)
            val eSum = AnalyticsEngine.summarize(energyVals, matching.size - energyVals.size)
            val dSum = AnalyticsEngine.summarize(diffVals, matching.size - diffVals.size)
            fun fmt(label: String, s: DescriptiveSummary) =
                if (s.n == 0) "$label: Not recorded (0/${s.n + s.nMissing})"
                else "$label: median ${"%.1f".format(Locale.US, s.median)} (IQR ${s.iqr?.let { "%.1f".format(Locale.US, it) } ?: "n/a"}, n=${s.n}, missing=${s.nMissing})"
            val limitation = if (fSum.n < AnalyticsEngine.MIN_INFERENCE_N || eSum.n < AnalyticsEngine.MIN_INFERENCE_N) {
                "Descriptive summary only; n < 5 suppresses uncertainty intervals."
            } else null
            return AskEmberAnswer(
                question = question,
                answer = listOf(fmt("Focus", fSum), fmt("Starting energy", eSum), fmt("Difficulty", dSum)).joinToString("\n"),
                rangeLabel = rangeLabel,
                sourceLabel = "sessions ratings",
                sampleSize = matching.size,
                limitation = limitation,
            )
        }

        // 7. Sessions count & active time
        if ("session" in q || "time" in q || "hour" in q || "minute" in q || "how much" in q || "how many" in q) {
            val rec = recordedTime(state.sessions, first, last, zone, now)
            val completedCount = state.sessions.count {
                it.kind == SessionKind.FOCUS &&
                    it.status == SessionStatus.FINISHED &&
                    Instant.ofEpochMilli(it.startedAtMs).atZone(zone).toLocalDate() in first..last
            }
            if (rec.sessions == 0 || rec.activeMs == null) {
                return AskEmberAnswer(question, "Not recorded: 0 focus sessions in this window.", rangeLabel, "sessions table", 0)
            }
            val recordedDays = rec.days.count { it.activeMs != null }
            return AskEmberAnswer(
                question = question,
                answer = "Recorded ${formatDuration(rec.activeMs)} across ${rec.sessions} focus sessions ($completedCount finished) on $recordedDays of ${rec.days.size} days.",
                rangeLabel = rangeLabel,
                sourceLabel = "sessions table",
                sampleSize = rec.sessions,
                limitation = if (recordedDays < rec.days.size) "${rec.days.size - recordedDays} days had no recorded session (treated as unrecorded, not zero)." else null,
            )
        }

        return AskEmberAnswer(
            question = question,
            answer = "I can answer deterministic local questions about: focus sessions & active time, task status/overdue items, time allocation by task or category, recent session history, focus/energy/difficulty medians, and recorded phone usage.",
            rangeLabel = rangeLabel,
            sourceLabel = "Local Ember engine (offline)",
            sampleSize = null,
            limitation = "Unsupported question family. No remote model is used.",
            supported = false,
        )
    }

    private fun answerUsage(
        question: String,
        rangeLabel: String,
        usageDay: UsageDayData?,
        usageAccess: UsageAccess,
    ): AskEmberAnswer {
        if (usageAccess != UsageAccess.GRANTED) {
            return AskEmberAnswer(
                question = question,
                answer = "Phone usage is not recorded because Android Usage Access is currently ${usageAccess.name.lowercase().replace('_', ' ')}. Enable Usage Access in Settings to track foreground app time.",
                rangeLabel = rangeLabel,
                sourceLabel = "Android UsageStats",
                sampleSize = null,
                limitation = "Missing permission is distinct from zero usage.",
            )
        }
        if (usageDay == null) {
            return AskEmberAnswer(
                question = question,
                answer = "Not recorded: no phone usage data has been captured for this day yet.",
                rangeLabel = rangeLabel,
                sourceLabel = "usage_windows / usage_intervals",
                sampleSize = 0,
            )
        }
        val top = usageDay.apps.take(3).joinToString(", ") { "${it.label ?: it.packageName}: ${formatDuration(it.observedForegroundMs)}" }
        val text = "Observed foreground phone usage: ${formatDuration(usageDay.observedForegroundMs)} across ${usageDay.apps.size} apps" +
            if (top.isNotBlank()) " ($top)." else "."
        return AskEmberAnswer(
            question = question,
            answer = text,
            rangeLabel = rangeLabel,
            sourceLabel = "usage_windows / usage_intervals",
            sampleSize = usageDay.apps.size,
            limitation = if (usageDay.coverage.reasons.isNotEmpty()) "Coverage notes: ${usageDay.coverage.reasons.joinToString()}" else null,
        )
    }

    internal fun parseDateRange(q: String, today: LocalDate): Triple<LocalDate, LocalDate, String> = when {
        "yesterday" in q -> Triple(today.minusDays(1), today.minusDays(1), "Yesterday")
        "last week" in q -> {
            val thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            Triple(thisMonday.minusWeeks(1), thisMonday.minusDays(1), "Last week")
        }
        "last 7" in q || "past 7" in q || "seven days" in q -> Triple(today.minusDays(6), today, "Last 7 days")
        "this week" in q || "week" in q -> Triple(rangeStart(TimeRange.WEEK, today), today, "This week")
        "last 30" in q || "past 30" in q -> Triple(today.minusDays(29), today, "Last 30 days")
        "this month" in q || "month" in q -> Triple(rangeStart(TimeRange.MONTH, today), today, "This month")
        "all time" in q || "ever" in q -> Triple(LocalDate.of(2020, 1, 1), today, "All recorded history")
        else -> Triple(today, today, "Today")
    }
}
