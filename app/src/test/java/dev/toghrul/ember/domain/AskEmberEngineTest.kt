package dev.toghrul.ember.domain

import dev.toghrul.ember.data.EmberState
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class AskEmberEngineTest {
    private val zone = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 11, 28)
    private val todayStartMs = today.atStartOfDay(zone).toInstant().toEpochMilli()
    private val clock = ClockReading(todayStartMs + 12 * 3_600_000L, 5000L, 1)

    @Test fun answersSessionsTasksAllocationAndHistoryAccurately() {
        val tasks = listOf(
            TaskRecord("t1", "Build Ember", categoryId = "c1", dueDate = "2026-11-25", createdAt = 1L),
            TaskRecord("t2", "Read paper", categoryId = "c2", dueDate = "2026-12-05", createdAt = 2L),
        )
        val cats = listOf(CategoryRecord("c1", "Engineering"), CategoryRecord("c2", "Research"))
        val sessions = listOf(
            SessionRecord("s1", "t1", SessionStatus.FINISHED, durationMs = 2_700_000L, remainingMs = 0L, startedAtMs = todayStartMs + 3_600_000L, endedAtMs = todayStartMs + 6_300_000L, activeSlot = null, activeDurationMs = 2_700_000L, focusRating = 4, startingEnergy = 4),
            SessionRecord("s2", "t2", SessionStatus.FINISHED, durationMs = 900_000L, remainingMs = 0L, startedAtMs = todayStartMs + 7_200_000L, endedAtMs = todayStartMs + 8_100_000L, activeSlot = null, activeDurationMs = 900_000L, focusRating = 3),
        )
        val state = EmberState(tasks = tasks, categories = cats, sessions = sessions, today = today, loading = false)

        val timeAns = AskEmberEngine.answer("How much active focus time did I record today?", state, clock, zone)
        assertTrue(timeAns.supported)
        assertEquals(2, timeAns.sampleSize)
        assertTrue(timeAns.answer.contains("1h 0m"))

        val overdueAns = AskEmberEngine.answer("Which tasks are overdue?", state, clock, zone)
        assertTrue(overdueAns.answer.contains("Build Ember"))
        assertFalse(overdueAns.answer.contains("Read paper"))

        val topAns = AskEmberEngine.answer("Which task used the most recorded time this week?", state, clock, zone)
        assertTrue(topAns.answer.contains("Build Ember"))

        val ratingAns = AskEmberEngine.answer("What is my median focus and energy this month?", state, clock, zone)
        assertTrue(ratingAns.answer.contains("Focus"))
        assertNotNull(ratingAns.limitation)
    }

    @Test fun usageDeniedAndUnsupportedQuestionsDegradeHonestly() {
        val state = EmberState(today = today, loading = false)
        val usageAns = AskEmberEngine.answer("How much phone usage did I record today?", state, clock, zone, usageDay = null, usageAccess = UsageAccess.NEEDS_ACCESS)
        assertTrue(usageAns.answer.contains("Usage Access"))
        assertFalse(usageAns.answer.contains("0m"))

        val unsupported = AskEmberEngine.answer("Tell me a joke about bananas", state, clock, zone)
        assertFalse(unsupported.supported)
        assertTrue(unsupported.answer.contains("deterministic local questions"))
    }
}
