package dev.toghrul.ember.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class UsageRulesTest {
    private fun event(t: Long, p: String?, type: UsageEventType, c: String? = "Main") = UsageEvent(t, p, c, type)
    private val range = UsageRange(0, 900_000)

    @Test fun overlappingAppsUnionToFifteenMinutesInsteadOfTwenty() {
        val result = replayUsage(listOf(event(0,"a",UsageEventType.RESUME), event(300_000,"b",UsageEventType.RESUME),
            event(600_000,"a",UsageEventType.PAUSE),event(900_000,"b",UsageEventType.PAUSE)),range)
        assertEquals(900_000L, unionDuration(result.intervals.map { it.range },range))
        assertEquals(600_000L, unionDuration(result.intervals.filter { it.packageName=="a" }.map { it.range },range))
        assertEquals(600_000L, unionDuration(result.intervals.filter { it.packageName=="b" }.map { it.range },range))
    }
    @Test fun samePackageActivitiesCountOnceAndPauseThenStopDoesNotCloseAnotherClass() {
        val result=replayUsage(listOf(event(0,"a",UsageEventType.RESUME,"One"),event(100,"a",UsageEventType.RESUME,"Two"),
            event(200,"a",UsageEventType.PAUSE,"One"),event(250,"a",UsageEventType.STOP,"One"),event(400,"a",UsageEventType.PAUSE,"Two")),UsageRange(0,500))
        assertEquals(400L,unionDuration(result.intervals.map { it.range },UsageRange(0,500)))
    }
    @Test fun emptyReadDoesNotEstablishZeroOrKnownIdle() {
        val result=replayUsage(emptyList(),range)
        assertFalse(result.knownAtEnd)
        assertTrue(result.uncertainties.any { it.reason==CoverageReason.SEED_UNKNOWN })
    }
    @Test fun startupCanEstablishKnownIdleButOrdinaryResumeCannot() {
        val result=replayUsage(listOf(event(10,null,UsageEventType.STARTUP)),range)
        assertTrue(result.knownAtEnd)
        assertTrue(result.uncertainties.any { it.range.endMs==10L })
        val complete=replayUsage(emptyList(),range,ReplayFrontier(known=true))
        assertTrue(complete.uncertainties.isEmpty())
        assertTrue(complete.intervals.isEmpty())
    }
    @Test fun orphanPauseUncertaintyDoesNotEraseAnotherAppsEvidence() {
        val result=replayUsage(listOf(event(10,"a",UsageEventType.RESUME),event(15,"b",UsageEventType.PAUSE),event(20,"a",UsageEventType.PAUSE)),UsageRange(0,30))
        assertEquals(10L,unionDuration(result.intervals.map { it.range },UsageRange(0,30)))
        assertTrue(result.uncertainties.any { it.appId=="b" })
    }
    @Test fun shutdownDiscardsOpenTailWithoutBridgingOfflineTime() {
        val result=replayUsage(listOf(event(10,"a",UsageEventType.RESUME),event(30,null,UsageEventType.SHUTDOWN),event(80,null,UsageEventType.STARTUP)),UsageRange(0,100))
        assertTrue(result.intervals.isEmpty())
        assertTrue(result.uncertainties.any { it.reason==CoverageReason.REBOOT_UNKNOWN })
    }
    @Test fun duplicateResumeAndMissingClassAreQualifiedAndReplayIsIdempotent() {
        val input=listOf(event(10,"a",UsageEventType.RESUME,null),event(11,"a",UsageEventType.RESUME,null),event(20,"a",UsageEventType.PAUSE,null))
        val result=replayUsage(input,UsageRange(0,30))
        assertEquals(10L,unionDuration(result.intervals.map { it.range },UsageRange(0,30)))
        assertTrue(result.uncertainties.any { it.reason==CoverageReason.INSTANCE_AMBIGUITY })
        assertEquals(result,replayUsage(input,UsageRange(0,30)))
    }
    @Test fun openIntervalIsAnEstimateAndCannotExtendBeyondFrozenEnd() {
        val result=replayUsage(listOf(event(10,"a",UsageEventType.RESUME)),UsageRange(0,30))
        assertEquals(20L,unionDuration(result.intervals.map { it.range },UsageRange(0,30)))
        assertTrue(result.intervals.single().provisional)
        assertTrue(result.uncertainties.any { it.reason==CoverageReason.OPEN_INTERVAL })
    }
    @Test fun dayBoundsRespectDstAndFutureDatesHaveNoElapsedRange() {
        fun day(d:String)=UsageRequest("r","phone",LocalDate.parse(d),"America/New_York",Long.MAX_VALUE).elapsedRange()!!
        assertEquals(82_800_000L,day("2026-03-08").let { it.endMs-it.startMs })
        assertEquals(90_000_000L,day("2026-11-01").let { it.endMs-it.startMs })
        assertNull(UsageRequest("r","p",LocalDate.parse("2026-11-10"),"UTC",0).elapsedRange())
    }
}
