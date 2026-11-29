package dev.toghrul.ember.data

import kotlinx.serialization.json.*
import dev.toghrul.ember.domain.*
import org.junit.Assert.*
import org.junit.Test

class NextStepBackupTest {
    private val tasks = listOf(TaskRecord("a", "Learning", createdAt = 1), TaskRecord("b", "Coding", createdAt = 2))
    private val step = NextStepRecord("one", "a", "Derive the gradient", 1000)
    @Test fun newBackupsDeclareNextStepHistoryInAVersionedEnvelope() {
        val document = Json.parseToJsonElement(BackupCodec.encode(Snapshot())).jsonObject
        assertEquals("New data must not be exported as an older backup version", CURRENT_BACKUP_VERSION, document["version"]!!.jsonPrimitive.int)
        assertEquals(JsonArray(emptyList()), document["nextSteps"])
    }
    @Test fun roundTripRetainsCurrentPreviousAndDoneStepsAcrossTasks() {
        val records = listOf(step, step.copy(id = "old", activeSlot = null, closedAtMs = 2000),
            step.copy(id = "done", activeSlot = null, completed = true, closedAtMs = 3000),
            step.copy(id = "other", taskId = "b"))
        val snapshot = Snapshot(tasks = tasks, nextSteps = records)
        assertEquals(snapshot, BackupCodec.decode(BackupCodec.encode(snapshot)))
    }
    @Test fun oldV1AndV2BackupsImportWithNoNextSteps() {
        val base = """"categories":[],"tasks":[{"id":"a","name":"Learning","createdAt":1}],"completions":[{"taskId":"a","date":"2026-01-01","zone":"UTC","note":"Keep the note"}]"""
        for (text in listOf("{\"version\":1,$base}", "{\"version\":2,$base,\"sessions\":[],\"preferences\":[]}")) {
            val decoded = BackupCodec.decode(text)
            assertTrue(decoded.nextSteps.isEmpty())
            assertEquals("Keep the note", decoded.completions.single().note)
        }
    }
    @Test fun incompleteV3CannotSilentlyWipeStepHistory() {
        val json = Json.parseToJsonElement(BackupCodec.encode(Snapshot(tasks = tasks, nextSteps = listOf(step)))).jsonObject
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode(JsonObject(json.filterKeys { it != "nextSteps" }).toString()) }
    }
    @Test fun invalidIdsOwnersLengthsAndActiveStatesAreRejected() {
        val invalid = listOf(
            listOf(step, step), listOf(step.copy(taskId = "missing")), listOf(step.copy(text = " ")),
            listOf(step.copy(text = "x".repeat(301))), listOf(step, step.copy(id = "two")),
            listOf(step.copy(activeSlot = null)), listOf(step.copy(completed = true)),
            listOf(step.copy(createdAtMs = -1)), listOf(step.copy(activeSlot = 2)),
            listOf(step.copy(activeSlot = null, closedAtMs = -1)), listOf(step.copy(id = "")))
        invalid.forEach { records ->
            assertThrows(IllegalArgumentException::class.java) { BackupCodec.validate(Snapshot(tasks = tasks, nextSteps = records)) }
        }
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.validate(Snapshot(version = 2, tasks = tasks, nextSteps = listOf(step))) }
    }
}
