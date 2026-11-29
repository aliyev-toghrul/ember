package dev.toghrul.ember.data

import dev.toghrul.ember.domain.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class GrowthBackupTest {
    @Test fun exportsCurrentVersionAndRequiresItsCollections() {
        val encoded = BackupCodec.encode(Snapshot())
        assertTrue(encoded.contains("\"version\": $CURRENT_BACKUP_VERSION"))
        assertTrue(runCatching { BackupCodec.decode("""{"version":4,"categories":[],"tasks":[],"completions":[],"sessions":[],"preferences":[],"nextSteps":[]}""") }.isFailure)
        assertTrue(runCatching { BackupCodec.decode("""{"version":5,"categories":[],"tasks":[],"completions":[],"sessions":[],"preferences":[],"nextSteps":[],"outcomes":[],"milestones":[],"workRecords":[],"recallPrompts":[],"recallAttempts":[]}""") }.isFailure)
        // A v6 backup must carry the reading collections.
        assertTrue(runCatching { BackupCodec.decode("""{"version":6,"categories":[],"tasks":[],"completions":[],"sessions":[],"preferences":[],"nextSteps":[],"outcomes":[],"milestones":[],"workRecords":[],"recallPrompts":[],"recallAttempts":[],"sessionIntervals":[],"availableTimeEntries":[],"googleTaskLists":[],"syncStates":[],"experimentConfigs":[],"dailyCheckins":[]}""") }.isFailure)
    }
    @Test fun oldV3AndInvalidGrowthCollectionsAreHandledBeforeReplacement() {
        val old = BackupCodec.decode("""{"version":3,"categories":[],"tasks":[{"id":"t","name":"ML","createdAt":1}],"completions":[],"sessions":[],"preferences":[],"nextSteps":[{"id":"n","taskId":"t","text":"Keep me","createdAtMs":1}]}""")
        assertEquals("Keep me", old.nextSteps.single().text)
        assertTrue(old.workRecords.isEmpty())
        val session = SessionRecord("s","t",startedAtMs=1)
        val base = Snapshot(tasks=old.tasks,sessions=listOf(session),outcomes=listOf(OutcomeRecord("o","t","Outcome")),
            milestones=listOf(MilestoneRecord("m","o","Step","Criterion",0)),workRecords=listOf(WorkRecord("s","m")))
        assertEquals(base,BackupCodec.decode(BackupCodec.encode(base)))
        val bad = listOf(
            base.copy(outcomes=base.outcomes + base.outcomes.single()),
            base.copy(outcomes=listOf(base.outcomes.single().copy(taskId="missing"))),
            base.copy(milestones=listOf(base.milestones.single().copy(currentSlot=2))),
            base.copy(workRecords=listOf(base.workRecords.single().copy(sourceSessionId="missing"))),
            base.copy(workRecords=listOf(base.workRecords.single().copy(artifactUrl="javascript:alert(1)"))),
            base.copy(workRecords=listOf(base.workRecords.single().copy(blocker="x".repeat(2001)))),
            base.copy(recallPrompts=listOf(RecallPromptRecord("p","s","Q","R",nextDate="2026-02-30",revision="r"))),
            base.copy(recallAttempts=listOf(RecallAttemptRecord("a","missing","Q","R","A",false,RecallAssessment.RECALLED,1)))
        )
        bad.forEach { invalid -> assertThrows(IllegalArgumentException::class.java) { BackupCodec.validate(invalid) } }
        val envelope=Json.parseToJsonElement(BackupCodec.encode(base)).jsonObject
        listOf("outcomes","milestones","workRecords","recallPrompts","recallAttempts").forEach { collection ->
            assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode(JsonObject(envelope.filterKeys { it != collection }).toString()) }
        }
    }
}
