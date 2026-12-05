package dev.toghrul.ember.data

import dev.toghrul.ember.domain.SyncStateRecord
import org.junit.Assert.*
import org.junit.Test

class GoogleTasksAutoSyncTest {
    private val now = 1_795_000_000_000L
    private fun state(lastSyncAtMs: Long?) = SyncStateRecord(GOOGLE_TASKS_PROVIDER, lastSyncAtMs = lastSyncAtMs, lastStatus = "OK")

    @Test fun neverConnectedNeverAutoSyncs() {
        assertFalse(shouldAutoSyncGoogleTasks(null, now))
        assertFalse(shouldAutoSyncGoogleTasks(state(null), now))
        // A failed first connection records a status but no successful sync time.
        assertFalse(shouldAutoSyncGoogleTasks(SyncStateRecord(GOOGLE_TASKS_PROVIDER, lastStatus = "NO_CREDENTIALS"), now))
    }

    @Test fun throttlesWithinTwoMinutesThenAllows() {
        assertEquals(120_000L, GOOGLE_TASKS_AUTO_SYNC_INTERVAL_MS)
        assertFalse(shouldAutoSyncGoogleTasks(state(now), now))
        assertFalse(shouldAutoSyncGoogleTasks(state(now - 119_999L), now))
        assertTrue(shouldAutoSyncGoogleTasks(state(now - 120_000L), now))
        assertTrue(shouldAutoSyncGoogleTasks(state(now - 3_600_000L), now))
        assertFalse(shouldAutoSyncGoogleTasks(state(now - 30_000L), now, minIntervalMs = 60_000L))
    }

    @Test fun clockMovedBackwardsDoesNotBlockSyncForever() {
        assertTrue(shouldAutoSyncGoogleTasks(state(now + 86_400_000L), now))
    }

    @Test fun singleFlightRejectsOverlappingSyncs() {
        val gate = SingleFlight()
        assertFalse(gate.active.value)
        assertTrue(gate.tryEnter())
        assertTrue(gate.active.value)
        assertFalse("A second sync while one is running is dropped", gate.tryEnter())
        gate.exit()
        assertFalse(gate.active.value)
        assertTrue("After the first finishes, a new sync may start", gate.tryEnter())
    }

    @Test fun singleFlightAdmitsExactlyOneOfManyConcurrentCallers() {
        val gate = SingleFlight()
        val admitted = java.util.concurrent.atomic.AtomicInteger()
        val start = java.util.concurrent.CountDownLatch(1)
        val threads = (1..8).map { Thread { start.await(); if (gate.tryEnter()) admitted.incrementAndGet() } }
        threads.forEach { it.start() }
        start.countDown()
        threads.forEach { it.join() }
        assertEquals(1, admitted.get())
    }
}
