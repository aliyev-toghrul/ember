package dev.toghrul.ember.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class ReminderRulesTest {
    @Test fun dstGapMovesToFirstValidLocalTime() {
        assertEquals(Instant.parse("2026-03-29T01:00:00Z"), nextReminder(LocalTime.of(2,30), Instant.parse("2026-03-28T23:00:00Z"), ZoneId.of("Europe/Berlin")))
    }
    @Test fun dstOverlapFiresOnceAndPastTimeSelectsTomorrow() {
        assertEquals(Instant.parse("2026-10-26T01:30:00Z"), nextReminder(LocalTime.of(2,30), Instant.parse("2026-10-25T00:45:00Z"), ZoneId.of("Europe/Berlin")))
    }
    @Test fun repeatIsFifteenMinutesAfterDelivery() { assertEquals(901_000L, followUpAt(1000)) }
    @Test fun suppressedOrCompletedTasksHaveNoReminder() {
        val p = TaskPreferencesRecord("t", reminderEnabled = true, reminderMinuteOfDay = 120, suppressedDate = "2026-10-22")
        assertFalse(reminderEligible(p, "2026-10-22", false, false, false))
        assertFalse(reminderEligible(p.copy(suppressedDate = null), "2026-10-22", true, false, false))
        assertFalse(reminderEligible(p.copy(suppressedDate = null), "2026-10-22", false, false, true))
        assertFalse(reminderEligible(p.copy(suppressedDate = null, deliveryDate = "2026-10-22", deliveredCount = 2), "2026-10-22", false, false, false))
    }
}
