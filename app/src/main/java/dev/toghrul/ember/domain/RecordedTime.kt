package dev.toghrul.ember.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

enum class TimeRange { TODAY, WEEK, MONTH }

/** `activeMs` is null for a day without any record. That is unknown, not zero work. */
data class DayTime(val date: LocalDate, val sessions: Int, val activeMs: Long?)

data class RecordedTime(
    val first: LocalDate,
    val last: LocalDate,
    val sessions: Int,
    val activeMs: Long?,
    val days: List<DayTime>,
    /** Task ID to recorded time, longest first. */
    val byTask: List<Pair<String, Long>>,
)

/** The calendar week starts on Monday. Ranges never extend past today. */
fun rangeStart(range: TimeRange, today: LocalDate): LocalDate = when (range) {
    TimeRange.TODAY -> today
    TimeRange.WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    TimeRange.MONTH -> today.withDayOfMonth(1)
}

/** Focus sessions by local start date, including cancelled and interrupted ones: their elapsed time was recorded. */
fun recordedTime(sessions: List<SessionRecord>, first: LocalDate, last: LocalDate, zone: ZoneId, now: ClockReading): RecordedTime {
    val dated = sessions.filter { it.kind == SessionKind.FOCUS }
        .map { Instant.ofEpochMilli(it.startedAtMs).atZone(zone).toLocalDate() to it }
        .filter { (date, _) -> date >= first && date <= last }
    val byDay = dated.groupBy({ it.first }, { it.second })
    val days = generateSequence(first) { if (it < last) it.plusDays(1) else null }.map { date ->
        val found = byDay[date].orEmpty()
        DayTime(date, found.size, if (found.isEmpty()) null else found.sumOf { elapsedMillis(it, now) })
    }.toList()
    val byTask = dated.map { it.second }.groupBy { it.taskId }
        .map { (task, found) -> task to found.sumOf { elapsedMillis(it, now) } }
        .sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })
    return RecordedTime(first, last, dated.size, if (dated.isEmpty()) null else byTask.sumOf { it.second }, days, byTask)
}

fun formatDuration(ms: Long): String {
    val minutes = ms / 60_000
    return when {
        ms > 0 && minutes == 0L -> "<1m"
        minutes < 60 -> "${minutes}m"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }
}

const val PRACTICE_POOL_HOURS = 10_000

/** All recorded focus time on one task, across every session ever. Descriptive only. */
data class PracticePool(val taskId: String, val totalMs: Long, val sessions: Int) {
    val hours: Double get() = totalMs / 3_600_000.0
    val shareOfPool: Double get() = totalMs / (PRACTICE_POOL_HOURS * 3_600_000.0)
}

fun practicePools(sessions: List<SessionRecord>, now: ClockReading): List<PracticePool> =
    sessions.filter { it.kind == SessionKind.FOCUS }.groupBy { it.taskId }
        .map { (task, found) -> PracticePool(task, found.sumOf { elapsedMillis(it, now) }, found.size) }
        .sortedWith(compareByDescending<PracticePool> { it.totalMs }.thenBy { it.taskId })
