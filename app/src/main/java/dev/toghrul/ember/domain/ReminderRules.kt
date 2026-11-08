package dev.toghrul.ember.domain

import java.time.*

fun nextReminder(time: LocalTime, after: Instant, zone: ZoneId): Instant {
    var date = after.atZone(zone).toLocalDate()
    repeat(3) {
        val local = date.atTime(time)
        val offsets = zone.rules.getValidOffsets(local)
        val at = if (offsets.isEmpty()) zone.rules.getTransition(local).dateTimeAfter.atZone(zone).toInstant()
            else local.atOffset(offsets.first()).toInstant()
        if (at > after) return at
        date = date.plusDays(1)
    }
    error("Could not find the next reminder.")
}
fun followUpAt(deliveredAtMs: Long): Long = deliveredAtMs + 900_000L
fun reminderEligible(p: TaskPreferencesRecord, date: String, completed: Boolean, archived: Boolean, focusing: Boolean): Boolean =
    p.reminderEnabled && p.reminderMinuteOfDay != null && !completed && !archived && !focusing &&
        p.suppressedDate != date && (p.deliveryDate != date || p.deliveredCount < 2)
