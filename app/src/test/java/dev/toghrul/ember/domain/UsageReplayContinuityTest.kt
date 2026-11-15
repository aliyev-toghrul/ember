package dev.toghrul.ember.domain

import org.junit.Assert.*
import org.junit.Test

class UsageReplayContinuityTest {
    private fun event(at: Long, type: UsageEventType, name: String? = "app", activity: String? = "Main") =
        UsageEvent(at, name, activity, type)

    @Test fun hourBoundaryCarriesOriginalEpisodeIdentityAndReplayDoesNotDuplicateTime() {
        val events = listOf(event(0, UsageEventType.STARTUP, null), event(40, UsageEventType.RESUME), event(150, UsageEventType.PAUSE))
        val head = replayUsage(events, UsageRange(0, 100))
        val tail = replayUsage(events, UsageRange(100, 200), head.frontier)
        val whole = replayUsage(events, UsageRange(0, 200))
        assertEquals(40L, head.frontier.open.single().startMs)
        assertTrue(head.frontier.known)
        assertTrue(head.intervals.single().provisional)
        assertFalse(tail.intervals.single().provisional)
        assertEquals(head.intervals.single().episodeId, tail.intervals.single().episodeId)
        assertEquals(whole.intervals.single().episodeId, tail.intervals.single().episodeId)
        assertEquals(unionDuration(whole.intervals.map { it.range }, UsageRange(0,200)),
            unionDuration((head.intervals + tail.intervals).map { it.range }, UsageRange(0,200)))
        assertTrue(tail.frontier.open.isEmpty())
        assertTrue(tail.frontier.known)
    }

    @Test fun rebootInvalidatesOnlyUnclosedEpisodeEvenWhenThePackageHasClosedEvidence() {
        val first = replayUsage(listOf(event(0, UsageEventType.STARTUP, null),
            event(10, UsageEventType.RESUME, activity = "Closed"), event(20, UsageEventType.PAUSE, activity = "Closed"),
            event(30, UsageEventType.RESUME, activity = "Unclosed")), UsageRange(0,100))
        val closed = first.intervals.single { !it.provisional }
        val open = first.intervals.single { it.provisional }
        val after = replayUsage(listOf(event(120, UsageEventType.SHUTDOWN, null),
            event(150, UsageEventType.STARTUP, null)), UsageRange(100,200), first.frontier)
        assertEquals(setOf(open.episodeId), after.invalidatedEpisodes)
        assertFalse(after.invalidatedEpisodes.contains(closed.episodeId))
        assertTrue(after.intervals.isEmpty())
        assertTrue(after.frontier.open.isEmpty())
    }

    @Test fun orphanPauseQualifiesItsPackageWithoutDiscardingAnOtherwiseKnownFrontier() {
        val result = replayUsage(listOf(event(10, UsageEventType.RESUME, "a"),
            event(15, UsageEventType.PAUSE, "b"), event(20, UsageEventType.PAUSE, "a")),
            UsageRange(0,30), ReplayFrontier(known = true))
        assertEquals(10L, unionDuration(result.intervals.map { it.range }, UsageRange(0,30)))
        assertTrue(result.frontier.known)
        assertTrue(result.uncertainties.any { it.appId == "b" && it.range == UsageRange(0,15) })
        assertFalse(result.uncertainties.any { it.reason == CoverageReason.SEED_UNKNOWN && it.appId == null })
    }

    @Test fun anUnknownFrontierStaysUnknownAcrossAnEmptyWindow() {
        val first = replayUsage(listOf(event(40, UsageEventType.RESUME)), UsageRange(0,100))
        val second = replayUsage(emptyList(), UsageRange(100,200), first.frontier)
        assertFalse(first.frontier.known)
        assertFalse(second.frontier.known)
        assertEquals(40L, second.frontier.open.single().startMs)
        assertEquals(first.intervals.single().episodeId, second.intervals.single().episodeId)
        assertTrue(second.uncertainties.any { it.reason == CoverageReason.SEED_UNKNOWN })
    }

    @Test fun differentActivitiesAndResumeTimesHaveDifferentStableEpisodeIdentities() {
        val first = replayUsage(listOf(event(10, UsageEventType.RESUME, activity = "One"),
            event(10, UsageEventType.RESUME, activity = "Two")), UsageRange(0,100))
        assertEquals(2, first.intervals.map { it.episodeId }.toSet().size)
        assertEquals(2, first.uncertainties.count { it.reason == CoverageReason.OPEN_INTERVAL })
        val second = replayUsage(listOf(event(11, UsageEventType.RESUME, activity = "One")), UsageRange(0,100))
        assertFalse(first.intervals.any { it.episodeId == second.intervals.single().episodeId })
        assertEquals(first, replayUsage(listOf(event(10, UsageEventType.RESUME, activity = "One"),
            event(10, UsageEventType.RESUME, activity = "Two")), UsageRange(0,100)))
    }
}
