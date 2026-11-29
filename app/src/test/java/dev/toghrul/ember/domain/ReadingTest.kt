package dev.toghrul.ember.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ReadingTest {
    private val today = LocalDate.parse("2026-11-29")
    private val goal = ReadingGoalRecord("g", "Deep Work", "Cal Newport", totalPages = 300, startPage = 20,
        startDate = "2026-11-20", targetDate = "2026-12-08", createdAtMs = 0)
    private fun log(date: String, page: Int) = ReadingLogRecord("$date", "g", date, page, 0)

    @Test fun noLogsMeansNothingRecordedNotZero() {
        val p = readingProgress(goal, emptyList(), today)
        assertEquals(20, p.currentPage)
        assertNull(p.pagesToday)
        assertTrue(p.week.all { it.pages == null })
        assertNull(p.recentPerRecordedDay)
        assertEquals(0, p.streak)
        assertEquals(10, p.daysLeft) // 29 Nov .. 8 Dec inclusive
        assertEquals(28, p.neededPerDay) // ceil(280 / 10)
    }

    @Test fun pagesReadAreDifferencesBetweenRecordedPages() {
        val logs = listOf(log("2026-11-26", 40), log("2026-11-28", 70), log("2026-11-29", 95))
        val p = readingProgress(goal, logs, today)
        assertEquals(95, p.currentPage)
        assertEquals(25, p.pagesToday)
        assertEquals(listOf(null, null, null, 20, null, 30, 25), p.week.map { it.pages })
        assertEquals(3, p.recordedDaysInWeek)
        assertEquals(25.0, p.recentPerRecordedDay!!, 1e-9)
        assertEquals(2, p.streak)
        // Today's reading counts toward today's quota: need is measured from page 70.
        assertEquals(23, p.neededPerDay) // ceil(230 / 10)
    }

    @Test fun streakSurvivesUntilTodayIsLogged() {
        val p = readingProgress(goal, listOf(log("2026-11-27", 30), log("2026-11-28", 45)), today)
        assertEquals(2, p.streak)
        assertNull(p.pagesToday)
    }

    @Test fun goingBackAPageCountsAsZeroNotNegative() {
        val p = readingProgress(goal, listOf(log("2026-11-28", 80), log("2026-11-29", 75)), today)
        assertEquals(0, p.pagesToday)
    }

    @Test fun finishedAndPastTargetHaveNoDailyNeed() {
        assertNull(readingProgress(goal, listOf(log("2026-11-29", 300)), today).neededPerDay)
        val late = readingProgress(goal, emptyList(), LocalDate.parse("2026-12-09"))
        assertEquals(0, late.daysLeft)
        assertNull(late.neededPerDay)
    }

    @Test fun validationRejectsBadInput() {
        fun bad(block: () -> Unit) = assertThrows(IllegalArgumentException::class.java) { block() }
        bad { validateReadingGoal(" ", 100, 0, today, today) }
        bad { validateReadingGoal("A", 0, 0, today, today) }
        bad { validateReadingGoal("A", 100, 100, today, today) }
        bad { validateReadingGoal("A", 100, 0, today, today.minusDays(1)) }
        bad { validateReadingPage(301, goal) }
        validateReadingGoal("A", 100, 0, today, today)
        validateReadingPage(300, goal)
    }

    @Test fun daysToReadRoundsUp() {
        assertEquals(16, daysToRead(320, 20))
        assertEquals(5, daysToRead(5, 0)) // a pace below 1 is treated as 1 page a day
    }
}
