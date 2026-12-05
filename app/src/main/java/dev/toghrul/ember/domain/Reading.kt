package dev.toghrul.ember.domain

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

/** A long-term reading goal: finish [totalPages] by [targetDate]. Pages are counted as "current page". */
@Serializable
@Entity(tableName = "reading_goals")
data class ReadingGoalRecord(
    @PrimaryKey val id: String,
    val title: String,
    val author: String? = null,
    val totalPages: Int,
    val startPage: Int = 0,
    val startDate: String,
    val targetDate: String,
    val createdAtMs: Long,
    val finishedAtMs: Long? = null,
    val archived: Boolean = false,
)

/** One entry per day: the page reached that day. Pages read = this page minus the previous recorded page. */
@Serializable
@Entity(
    tableName = "reading_logs",
    foreignKeys = [ForeignKey(entity = ReadingGoalRecord::class, parentColumns = ["id"], childColumns = ["goalId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["goalId", "date"], unique = true)],
)
data class ReadingLogRecord(
    @PrimaryKey val id: String,
    val goalId: String,
    val date: String,
    val page: Int,
    val loggedAtMs: Long,
)

const val MAX_BOOK_PAGES = 20_000
const val MAX_BOOK_TITLE = 120

fun validateReadingGoal(title: String, totalPages: Int, startPage: Int, startDate: LocalDate, targetDate: LocalDate) {
    require(title.trim().length in 1..MAX_BOOK_TITLE) { "Book title must contain 1–$MAX_BOOK_TITLE characters." }
    require(totalPages in 1..MAX_BOOK_PAGES) { "Total pages must be between 1 and $MAX_BOOK_PAGES." }
    require(startPage in 0 until totalPages) { "Starting page must be below the total page count." }
    require(!targetDate.isBefore(startDate)) { "Target date cannot be before the start date." }
}

fun validateReadingPage(page: Int, goal: ReadingGoalRecord) {
    require(page in 0..goal.totalPages) { "Page must be between 0 and ${goal.totalPages}." }
}

data class ReadingDay(val date: LocalDate, val pages: Int?)

data class ReadingProgress(
    val currentPage: Int,
    val pagesLeft: Int,
    /** Days from today to the target date, counting today. 0 when the target date has passed. */
    val daysLeft: Int,
    /** Pages per day needed from today to finish on the target date. Null when finished or past the date. */
    val neededPerDay: Int?,
    /** Pages read today, or null when nothing was recorded today (not zero). */
    val pagesToday: Int?,
    /** Last 7 calendar days, oldest first. A null day has no record. */
    val week: List<ReadingDay>,
    /** Mean pages per recorded day in the last 7 days; null when fewer than 2 days were recorded. */
    val recentPerRecordedDay: Double?,
    val recordedDaysInWeek: Int,
    /** Consecutive days with a record, ending today or yesterday. */
    val streak: Int,
    val finished: Boolean,
)

/** Page reached at the end of each recorded day. A lower page than the day before counts as 0 pages read. */
private fun dailyPages(goal: ReadingGoalRecord, logs: List<ReadingLogRecord>): Map<LocalDate, Int> =
    logs.filter { it.goalId == goal.id }.associate { LocalDate.parse(it.date) to it.page }

fun readingProgress(goal: ReadingGoalRecord, logs: List<ReadingLogRecord>, today: LocalDate): ReadingProgress {
    val byDay = dailyPages(goal, logs).toSortedMap()
    val current = byDay.values.lastOrNull() ?: goal.startPage
    fun pageBefore(day: LocalDate) = byDay.headMap(day).values.lastOrNull() ?: goal.startPage
    fun readOn(day: LocalDate): Int? = byDay[day]?.let { (it - pageBefore(day)).coerceAtLeast(0) }
    val target = LocalDate.parse(goal.targetDate)
    val daysLeft = (ChronoUnit.DAYS.between(today, target) + 1).toInt().coerceAtLeast(0)
    val left = (goal.totalPages - current).coerceAtLeast(0)
    val finished = left == 0 || goal.finishedAtMs != null
    // Today's own reading counts toward today's quota, so measure the need from the page reached before today.
    val leftAtStartOfToday = (goal.totalPages - pageBefore(today)).coerceAtLeast(0)
    val needed = if (finished || daysLeft == 0) null else ceil(leftAtStartOfToday.toDouble() / daysLeft).toInt()
    val week = (6 downTo 0).map { back -> today.minusDays(back.toLong()).let { ReadingDay(it, readOn(it)) } }
    val recorded = week.mapNotNull { it.pages }
    var streak = 0
    var cursor = if (byDay.containsKey(today)) today else today.minusDays(1)
    while (byDay.containsKey(cursor)) { streak++; cursor = cursor.minusDays(1) }
    return ReadingProgress(current, left, daysLeft, needed, readOn(today), week,
        if (recorded.size >= 2) recorded.average() else null, recorded.size, streak, finished)
}

fun readingFraction(goal: ReadingGoalRecord, progress: ReadingProgress): Float =
    (progress.currentPage.toFloat() / goal.totalPages).coerceIn(0f, 1f)

/** Days needed to read [pages] at [pagesPerDay], rounded up. */
fun daysToRead(pages: Int, pagesPerDay: Int): Int = ceil(pages.toDouble() / pagesPerDay.coerceAtLeast(1)).toInt()

/** Suggested queue. Page counts are approximate print editions; the user edits them to match their copy. */
data class BookSuggestion(val title: String, val author: String, val pages: Int)

val readingQueue = listOf(
    BookSuggestion("Atomic Habits", "James Clear", 320),
    BookSuggestion("Deep Work", "Cal Newport", 296),
    BookSuggestion("Outliers", "Malcolm Gladwell", 336),
    BookSuggestion("Born a Crime", "Trevor Noah", 304),
    BookSuggestion("Thinking, Fast and Slow", "Daniel Kahneman", 499),
    BookSuggestion("The Demon-Haunted World", "Carl Sagan", 457),
)

/**
 * The book offered when nothing is being read: Atomic Habits first, then the next queued book not yet tracked.
 * Page counts are print estimates; the user edits them to match their PDF.
 */
fun initialReadingSuggestion(goals: List<ReadingGoalRecord>): BookSuggestion =
    readingQueue.firstOrNull { s -> goals.none { it.title.equals(s.title, ignoreCase = true) } } ?: readingQueue.first()
