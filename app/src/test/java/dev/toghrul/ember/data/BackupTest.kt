package dev.toghrul.ember.data

import dev.toghrul.ember.domain.*
import org.junit.Assert.*
import org.junit.Test

class BackupTest {
    private val valid = Snapshot(categories = listOf(CategoryRecord("c", "Learning")),
        tasks = listOf(TaskRecord("a", "ML", categoryId = "c", createdAt = 1)),
        completions = listOf(CompletionRecord("a", "2026-01-01", "Asia/Baku", "Reviewed trees")))

    @Test fun backupRoundTripPreservesAllRecords() {
        assertEquals(valid, BackupCodec.decode(BackupCodec.encode(valid)))
    }
    @Test fun unknownVersionIsRejected() { rejected(valid.copy(version = 5)) }
    @Test fun duplicateTasksAreRejected() { rejected(valid.copy(tasks = valid.tasks + valid.tasks)) }
    @Test fun duplicateCategoryNamesAreRejected() {
        rejected(valid.copy(categories = valid.categories + CategoryRecord("d", "learning")))
    }
    @Test fun duplicateCompletionDaysAreRejected() { rejected(valid.copy(completions = valid.completions + valid.completions)) }
    @Test fun orphanCompletionIsRejected() { rejected(valid.copy(tasks = emptyList())) }
    @Test fun orphanCategoryIsRejected() { rejected(valid.copy(categories = emptyList())) }
    @Test fun impossibleDateIsRejected() { rejected(valid.copy(completions = listOf(CompletionRecord("a", "2026-02-30", "UTC")))) }
    @Test fun invalidTimeZoneIsRejected() { rejected(valid.copy(completions = listOf(CompletionRecord("a", "2026-01-01", "Imaginary/Zone")))) }
    @Test fun blankTaskNameIsRejected() { rejected(valid.copy(tasks = listOf(valid.tasks.single().copy(name = " ")))) }
    @Test fun malformedJsonIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode("{broken") }
    }
    @Test fun emptyJsonCannotMasqueradeAsAnEmptyBackup() {
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode("{}") }
    }
    @Test fun missingHistoryCannotSilentlyEraseSavedHistory() {
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode("{\"version\":1,\"tasks\":[],\"categories\":[]}") }
    }
    private fun rejected(s: Snapshot) {
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode(BackupCodec.encode(s)) }
    }
}
