package dev.toghrul.ember.data

import dev.toghrul.ember.domain.*
import java.util.UUID

suspend fun EmberStore.saveRecall(expected: RecallPromptRecord?, prompt: RecallPromptRecord) = mutate {
    val source = dao.sessions().firstOrNull { it.id == prompt.sourceSessionId } ?: error("Notebook source not found.")
    requireActiveTask(source.taskId)
    require(dao.recallPrompts().firstOrNull { it.id == prompt.id } == expected) { "This question has changed. Reopen it." }
    require(expected == null || expected.sourceSessionId == prompt.sourceSessionId) { "A question keeps its original source." }
    require(source.kind == SessionKind.FOCUS && (source.title.isNotBlank() || source.note.isNotBlank() || dao.workRecords().any { it.sessionId == source.id && it.savedAtMs != null })) { "Save a work record or Notebook entry first." }
    dao.saveRecallPrompt(prompt.copy(revision = UUID.randomUUID().toString()))
    validateGrowth(dao.snapshot())
}

suspend fun EmberStore.recordRecall(expected: RecallPromptRecord, operationId: String, answer: String, mental: Boolean,
    assessment: RecallAssessment, nextDate: String?) = mutate {
    // Retried callbacks are idempotent, but an operation ID cannot be reused for a different answer.
    val previous = dao.recallAttempts().firstOrNull { it.id == operationId }
    if (previous != null) {
        require(previous.promptId == expected.id && previous.question == expected.question && previous.reference == expected.reference && previous.answer == answer.trim() && previous.mental == mental && previous.assessment == assessment) { "This save was already used for another attempt." }
        return@mutate
    }
    require(dao.recallPrompts().firstOrNull { it.id == expected.id } == expected && !expected.archived) { "This question has changed. Reopen it before practicing." }
    val source = dao.sessions().first { it.id == expected.sourceSessionId }
    requireActiveTask(source.taskId)
    validReviewDate(nextDate)
    dao.saveRecallAttempt(RecallAttemptRecord(operationId, expected.id, expected.question, expected.reference, answer.trim(), mental, assessment, clock().wallMs))
    dao.saveRecallPrompt(expected.copy(nextDate = nextDate, revision = UUID.randomUUID().toString()))
    validateGrowth(dao.snapshot())
}
