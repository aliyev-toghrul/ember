package dev.toghrul.ember.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TaskRecommenderTest {
    private val zone = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 11, 28)
    private val baseMs = today.minusDays(2).atStartOfDay(zone).toInstant().toEpochMilli()

    @Test fun ranksByAvailableTimePriorityDueDateDurationEnergyAndPerformance() {
        val urgentQuick = TaskRecord("t1", "Urgent bugfix", priority = TaskPriority.URGENT.value, dueDate = "2026-11-28", createdAt = 1L)
        val lowLong = TaskRecord("t2", "Long refactor", priority = TaskPriority.LOW.value, dueDate = "2026-12-20", createdAt = 2L)
        val brandNew = TaskRecord("t3", "New reading", priority = TaskPriority.MEDIUM.value, createdAt = 3L)

        val sessions = listOf(
            SessionRecord("s1", "t1", SessionStatus.FINISHED, durationMs = 1_500_000L, remainingMs = 0L, startedAtMs = baseMs, endedAtMs = baseMs + 1_500_000L, activeSlot = null, activeDurationMs = 1_500_000L, difficultyRating = 4, focusRating = 5, startingEnergy = 4, outcome = SessionOutcome.PAUSED_FOR_LATER),
            SessionRecord("s2", "t1", SessionStatus.FINISHED, durationMs = 1_800_000L, remainingMs = 0L, startedAtMs = baseMs + 3_600_000L, endedAtMs = baseMs + 5_400_000L, activeSlot = null, activeDurationMs = 1_800_000L, difficultyRating = 4, focusRating = 4, startingEnergy = 4, outcome = SessionOutcome.PAUSED_FOR_LATER),
            SessionRecord("s3", "t2", SessionStatus.FINISHED, durationMs = 7_200_000L, remainingMs = 0L, startedAtMs = baseMs, endedAtMs = baseMs + 7_200_000L, activeSlot = null, activeDurationMs = 7_200_000L, difficultyRating = 5, focusRating = 2, startingEnergy = 4, outcome = SessionOutcome.ABANDONED),
            SessionRecord("s4", "t2", SessionStatus.FINISHED, durationMs = 7_200_000L, remainingMs = 0L, startedAtMs = baseMs + 8_000_000L, endedAtMs = baseMs + 15_200_000L, activeSlot = null, activeDurationMs = 7_200_000L, difficultyRating = 5, focusRating = 2, startingEnergy = 4, outcome = SessionOutcome.ABANDONED),
        )

        val recs = TaskRecommender.recommend(
            tasks = listOf(lowLong, brandNew, urgentQuick),
            sessions = sessions,
            preferences = emptyList(),
            availableMinutes = 30,
            currentEnergy = 4,
            today = today,
            zone = zone,
        )

        assertEquals(3, recs.size)
        assertEquals("t1", recs.first().task.id)
        assertFalse(recs.first().insufficientHistory)
        assertEquals(2, recs.first().historicalSessionCount)
        assertEquals(27, recs.first().medianDurationMinutes)
        assertEquals(5, recs.first().factors.size)

        val newRec = recs.first { it.task.id == "t3" }
        assertTrue(newRec.insufficientHistory)
        assertTrue(newRec.rationale.contains("Limited history"))
    }
}
