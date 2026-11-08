package dev.toghrul.ember.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class StatisticsTest {
    private val today = LocalDate.parse("2026-01-02")
    private val task = TaskRecord("a", "ML review", createdAt = 1)
    private fun entries(vararg dates: String) = dates.map { CompletionRecord("a", it, "Asia/Baku") }

    @Test fun currentCrossesYearAndIgnoresDuplicates() {
        val s = statistics(task, entries("2025-12-31", "2026-01-01", "2026-01-02", "2026-01-02"), today)
        assertEquals(3, s.current); assertEquals(3, s.best); assertEquals(3, s.total)
        assertTrue(s.completedToday)
    }
    @Test fun yesterdayRemainsActiveUntilTodayEnds() {
        assertEquals(2, statistics(task, entries("2025-12-31", "2026-01-01"), today).current)
    }
    @Test fun missedDayResetsCurrentButPreservesBest() {
        val s = statistics(task, entries("2025-12-30", "2025-12-31"), today)
        assertEquals(0, s.current); assertEquals(2, s.best)
    }
    @Test fun futureEntriesCannotExtendStreakOrTotal() {
        val s = statistics(task, entries("2026-01-02", "2026-01-03"), today)
        assertEquals(1, s.current); assertEquals(1, s.total); assertEquals(1, s.best)
    }
    @Test fun leapDayIsConsecutive() {
        assertEquals(3, statistics(task, entries("2024-02-28", "2024-02-29", "2024-03-01"), LocalDate.parse("2024-03-01")).best)
    }
    @Test fun emptyHistoryStartsAtZero() {
        assertEquals(TaskStats(0, 0, 0, false), statistics(task, emptyList(), today))
    }
    @Test fun otherTasksCannotChangeStatistics() {
        assertEquals(0, statistics(task, listOf(CompletionRecord("b", "2026-01-02", "UTC")), today).total)
    }
    @Test fun oneMissedTaskResetsWhileOtherTasksContinue() {
        val a = TaskRecord("a", "Reading")
        val b = TaskRecord("b", "Coding")
        val history = (1..4).flatMap { day ->
            listOf(CompletionRecord("a", "2026-10-0$day", "Asia/Baku"),
                CompletionRecord("b", "2026-10-0$day", "Asia/Baku"))
        } + listOf(CompletionRecord("b", "2026-10-05", "Asia/Baku"))
        val nextDay = LocalDate.parse("2026-10-06")
        assertEquals(TaskStats(0, 4, 4, false), statistics(a, history, nextDay))
        assertEquals(TaskStats(5, 5, 5, false), statistics(b, history, nextDay))
        val resumed = history + CompletionRecord("a", "2026-10-06", "Asia/Baku")
        assertEquals(TaskStats(1, 4, 5, true), statistics(a, resumed, nextDay))
    }
    @Test fun missingAllTasksResetsEachIndependentlyWithoutDeletingHistory() {
        val history = entries("2025-12-30", "2025-12-31") +
            listOf(CompletionRecord("b", "2025-12-31", "UTC"))
        assertEquals(TaskStats(0, 2, 2, false), statistics(task, history, today))
        assertEquals(TaskStats(0, 1, 1, false), statistics(TaskRecord("b", "Coding"), history, today))
    }
    @Test fun undoOnlyChangesTheSelectedTasksStreak() {
        val history = entries("2025-12-31", "2026-01-02") + listOf(
            CompletionRecord("b", "2026-01-01", "UTC"), CompletionRecord("b", "2026-01-02", "UTC"))
        val afterUndo = history.filterNot { it.taskId == "a" && it.date == "2026-01-02" }
        assertEquals(TaskStats(0, 1, 1, false), statistics(task, afterUndo, today))
        assertEquals(TaskStats(2, 2, 2, true), statistics(TaskRecord("b", "Coding"), afterUndo, today))
    }
    @Test fun sevenDayRangeIncludesTodayAndExcludesEighthDay() {
        val ranked = rankTasks(listOf(task), entries("2025-12-26", "2025-12-27", "2026-01-02"), today, 7)
        assertEquals(2, ranked.single().count)
    }
    @Test fun leaderboardExcludesArchivedAndBreaksTiesByStreak() {
        val b = TaskRecord("b", "SQL", createdAt = 0)
        val c = TaskRecord("c", "Archived", archived = true)
        val e = entries("2026-01-01", "2026-01-02") + listOf(
            CompletionRecord("b", "2025-12-28", "UTC"), CompletionRecord("b", "2026-01-02", "UTC"),
            CompletionRecord("c", "2026-01-02", "UTC"))
        assertEquals(listOf("a", "b"), rankTasks(listOf(b, c, task), e, today, 30).map { it.task.id })
    }
    @Test fun undoRecomputesBestFromRemainingHistory() {
        assertEquals(1, statistics(task, entries("2025-12-31", "2026-01-02"), today).best)
    }
}
