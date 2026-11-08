package dev.toghrul.ember.data

import dev.toghrul.ember.domain.*
import org.junit.Assert.*
import org.junit.Test

class SessionBackupTest {
    private val task = TaskRecord("t","ML",createdAt=1)
    private fun finished() = SessionRecord("s","t",status=SessionStatus.FINISHED,remainingMs=0,startedAtMs=1000,endedAtMs=3001000,activeSlot=null,title="Backpropagation",note="Chain rule",reviewed=true)
    @Test fun v1BackupHasSafeDefaults() {
        val old = """{"version":1,"categories":[],"tasks":[],"completions":[]}"""
        val decoded = BackupCodec.decode(old)
        assertTrue(decoded.sessions.isEmpty()); assertTrue(decoded.preferences.isEmpty())
    }
    @Test fun v2RoundTripPreservesNotebookTitleAndContent() {
        val snapshot=Snapshot(version=2,tasks=listOf(task),sessions=listOf(finished()))
        assertEquals(snapshot,BackupCodec.decode(BackupCodec.encode(snapshot)))
    }
    @Test fun malformedOrIncompleteV2CannotWipeData() {
        for (text in listOf("""{"version":2,"categories":[],"tasks":[],"completions":[]}""", """{"version":9,"categories":[],"tasks":[],"completions":[]}""")) {
            try { BackupCodec.decode(text); fail("Incomplete envelope accepted") } catch (_:IllegalArgumentException) {}
        }
    }
    @Test fun orphanOversizeAndInvalidTimerAreRejected() {
        val bad = listOf(finished().copy(taskId="missing"),finished().copy(title="a".repeat(121)),finished().copy(note="a".repeat(2001)),finished().copy(remainingMs=-1))
        for (s in bad) {
            try { BackupCodec.validate(Snapshot(tasks=listOf(task),sessions=listOf(s))); fail("Invalid session accepted") } catch (_:IllegalArgumentException) {}
        }
    }
}
