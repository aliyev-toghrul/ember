package dev.toghrul.ember.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class RecordedTimeTest {
    private val zone = ZoneId.of("Asia/Baku")
    private val today = LocalDate.parse("2026-11-28") // Saturday
    private val now = ClockReading(0, 0, 1)
    private fun at(date: String, time: String) = LocalDate.parse(date).atTime(java.time.LocalTime.parse(time)).atZone(zone).toInstant().toEpochMilli()
    private fun done(id: String, start: Long, minutes: Int, task: String = "t", kind: SessionKind = SessionKind.FOCUS) =
        SessionRecord(id, task, SessionStatus.FINISHED, kind, durationMs = minutes * 60_000L, remainingMs = 0,
            startedAtMs = start, activeSlot = null, activeDurationMs = minutes * 60_000L)

    @Test fun rangesStartOnTodayMondayAndFirstOfMonth() {
        assertEquals(today, rangeStart(TimeRange.TODAY, today))
        assertEquals(LocalDate.parse("2026-11-23"), rangeStart(TimeRange.WEEK, today))
        assertEquals(LocalDate.parse("2026-11-01"), rangeStart(TimeRange.MONTH, today))
    }

    @Test fun emptyRangeIsUnknownNotZero() {
        val result = recordedTime(emptyList(), today, today, zone, now)
        assertEquals(0, result.sessions)
        assertNull(result.activeMs)
        assertNull(result.days.single().activeMs)
    }

    @Test fun groupsByLocalStartDateAndIgnoresBreaks() {
        val sessions = listOf(
            done("late", at("2026-11-27", "23:59"), 30),
            done("early", at("2026-11-28", "00:00"), 20, "b"),
            done("more", at("2026-11-28", "10:00"), 25),
            done("rest", at("2026-11-28", "11:00"), 10, kind = SessionKind.BREAK),
        )
        val day = recordedTime(sessions, today, today, zone, now)
        assertEquals(2, day.sessions)
        assertEquals(45 * 60_000L, day.activeMs)
        val week = recordedTime(sessions, rangeStart(TimeRange.WEEK, today), today, zone, now)
        assertEquals(6, week.days.size)
        assertEquals(30 * 60_000L, week.days[4].activeMs)
        assertNull(week.days[0].activeMs)
        assertEquals(listOf("t" to 55 * 60_000L, "b" to 20 * 60_000L), week.byTask)
    }

    @Test fun durationsReadPlainly() {
        assertEquals("0m", formatDuration(0))
        assertEquals("<1m", formatDuration(5_000))
        assertEquals("59m", formatDuration(59 * 60_000L))
        assertEquals("2h 5m", formatDuration(125 * 60_000L))
    }

    @Test fun practicePoolSumsLifetimeFocusPerTaskOnly() {
        val pools = practicePools(listOf(done("a", 0, 90), done("b", 0, 30), done("c", 0, 60, "x"), done("r", 0, 10, kind = SessionKind.BREAK)), now)
        assertEquals(listOf("t", "x"), pools.map { it.taskId })
        assertEquals(2, pools[0].sessions)
        assertEquals(2.0, pools[0].hours, 1e-9)
        assertEquals(2.0 / 10_000, pools[0].shareOfPool, 1e-12)
        assertTrue(practicePools(emptyList(), now).isEmpty())
    }
}
