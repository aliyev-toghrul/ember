package dev.toghrul.ember.domain

import org.junit.Assert.*
import org.junit.Test

class SessionRulesTest {
    private fun running() = SessionRecord("s", "t", durationMs = 3_000_000, remainingMs = 3_000_000,
        startedAtMs = 1_000_000, segmentElapsedMs = 10_000, bootCount = 4, deadlineWallMs = 4_000_000)
    @Test fun fiftyMinuteSessionCountsDeviceSleepAndIgnoresWallClockChanges() {
        assertEquals(2_400_000L, remainingMillis(running(), ClockReading(99_000_000, 610_000, 4)))
    }
    @Test fun pauseExcludesElapsedTime() {
        assertEquals(2_400_000L, remainingMillis(running().copy(status = SessionStatus.PAUSED, remainingMs = 2_400_000), ClockReading(99_000_000, 99_000_000, 4)))
    }
    @Test fun rebootUsesPersistedDeadlineAndClamps() {
        assertEquals(500_000L, remainingMillis(running(), ClockReading(3_500_000, 50, 5)))
        assertEquals(0L, remainingMillis(running(), ClockReading(9_000_000, 50, 5)))
    }
    @Test fun overdueNeverGoesNegative() {
        assertEquals(0L, remainingMillis(running(), ClockReading(9_000_000, 9_000_000, 4)))
    }
    @Test fun preferredDurationDefaultsToFiftyAndRejectsInvalidInput() {
        assertEquals(50, TaskPreferencesRecord("t").focusMinutes)
        for (m in listOf(0, MAX_SESSION_MINUTES + 1)) {
            try { validateFocusMinutes(m); fail("Invalid duration accepted") } catch (_: IllegalArgumentException) { }
        }
    }
    @Test fun breakDurationIsTenMinutes() { assertEquals(600_000L, BREAK_DURATION_MS) }
    @Test fun dueDatesAndAvailableTimeAreValidated() {
        assertNull(validateDueDate(null)); assertNull(validateDueDate("  "))
        assertEquals("2026-12-05", validateDueDate(" 2026-12-05 "))
        for (bad in listOf("2026-02-30", "not-a-date", "2026-1-5")) {
            try { validateDueDate(bad); fail("Accepted $bad") } catch (_: IllegalArgumentException) { }
        }
        validateAvailableMinutes(1); validateAvailableMinutes(1440)
        for (bad in listOf(0, -30, 1441)) { try { validateAvailableMinutes(bad); fail("Accepted $bad") } catch (_: IllegalArgumentException) { } }
        validateAvailableWindow(1000, 1001)
        try { validateAvailableWindow(1000, 1000); fail("Empty window accepted") } catch (_: IllegalArgumentException) { }
    }
}
