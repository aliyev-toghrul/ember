package dev.toghrul.ember.domain

import org.junit.Assert.*
import org.junit.Test

class PracticeTopicsTest {
    private val now = ClockReading(0, 0, 1)
    private fun focus(id: String, task: String, minutes: Int, kind: SessionKind = SessionKind.FOCUS) =
        SessionRecord(id, task, SessionStatus.FINISHED, kind, durationMs = minutes * 60_000L, remainingMs = 0,
            startedAtMs = 0, activeSlot = null, activeDurationMs = minutes * 60_000L)

    @Test fun topicIsTheTextBeforeTheFirstColon() {
        assertEquals("ML", practiceTopic("ML: Learn XGBoost"))
        assertEquals("ML", practiceTopic("  ML :  Read a paper"))
        assertEquals("Deep  Work".replace("  ", " "), practiceTopic("Deep   Work: chapter 2"))
        assertEquals("Read & take notes", practiceTopic("Read & take notes")) // no colon: whole name
        assertEquals(": odd", practiceTopic(": odd")) // nothing before the colon: whole name
        assertEquals("Untitled", practiceTopic("   "))
    }

    @Test fun poolsGroupTasksBySharedTopicIgnoringCase() {
        val tasks = listOf(
            TaskRecord("xgb", "ML: Learn XGBoost", createdAt = 1),
            TaskRecord("paper", "ml: Read a paper", createdAt = 1, sourceProvider = TaskSourceProvider.GOOGLE_TASKS, externalTaskId = "g"),
            TaskRecord("old", "ML: Linear models", createdAt = 1, archived = true),
            TaskRecord("gym", "Gym", createdAt = 1),
        )
        val sessions = listOf(
            focus("1", "xgb", 120), focus("2", "paper", 30), focus("3", "old", 30),
            focus("4", "gym", 60), focus("5", "gym", 10, SessionKind.BREAK),
            focus("6", "deleted-task", 15),
        )
        val pools = topicPools(sessions, tasks, now)
        assertEquals(listOf("ML", "Gym", "Removed task"), pools.map { it.topic })
        val ml = pools.first()
        assertEquals(3.0, ml.hours, 1e-9) // 120 + 30 + 30 minutes, archived and Google tasks included
        assertEquals(3, ml.sessions)
        assertEquals(setOf("xgb", "paper", "old"), ml.taskIds.toSet())
        assertEquals(3.0 / 10_000, ml.shareOfPool, 1e-12)
        assertEquals(1.0, pools[1].hours, 1e-9) // the break is not practice
        assertTrue(topicPools(emptyList(), tasks, now).isEmpty())
    }

    @Test fun shownSpellingComesFromTheTaskWithMostTime() {
        val tasks = listOf(TaskRecord("a", "ml: quick", createdAt = 1), TaskRecord("b", "ML: deep", createdAt = 1))
        val pools = topicPools(listOf(focus("1", "a", 10), focus("2", "b", 90)), tasks, now)
        assertEquals(listOf("ML"), pools.map { it.topic })
    }
}
