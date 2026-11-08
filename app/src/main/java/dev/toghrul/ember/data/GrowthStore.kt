package dev.toghrul.ember.data

import dev.toghrul.ember.domain.*
import java.util.UUID

internal suspend fun EmberStore.requireActiveTask(taskId: String) {
    require(dao.tasks().any { it.id == taskId && !it.archived }) { "This task is archived or no longer exists." }
}

suspend fun EmberStore.createOutcome(taskId: String, title: String, milestoneTitle: String, condition: String): String = mutate {
    requireActiveTask(taskId)
    require(dao.outcomes().none { it.taskId == taskId && it.activeSlot != null }) { "This task already has an active roadmap." }
    val id = UUID.randomUUID().toString()
    dao.saveOutcome(OutcomeRecord(id, taskId, title.trim()))
    dao.saveMilestone(MilestoneRecord(UUID.randomUUID().toString(), id, milestoneTitle.trim(), condition.trim(), 0, currentSlot = 1))
    validateGrowth(dao.snapshot())
    id
}

suspend fun EmberStore.addMilestone(expected: OutcomeRecord, title: String, condition: String) = mutate {
    requireActiveTask(expected.taskId)
    require(dao.outcomes().firstOrNull { it.id == expected.id } == expected && expected.activeSlot == 1) { "This roadmap has changed or is closed." }
    dao.saveMilestone(MilestoneRecord(UUID.randomUUID().toString(), expected.id, title.trim(), condition.trim(),
        (dao.milestones().filter { it.outcomeId == expected.id }.maxOfOrNull { it.position } ?: -1) + 1))
    validateGrowth(dao.snapshot())
}

suspend fun EmberStore.changeMilestone(expected: MilestoneRecord, select: Boolean = false, completed: Boolean = expected.completed) = mutate {
    val outcome = dao.outcomes().firstOrNull { it.id == expected.outcomeId } ?: error("Roadmap not found.")
    requireActiveTask(outcome.taskId)
    require(outcome.activeSlot == 1 && !expected.archived) { "Reopen the roadmap before changing its milestones." }
    require(dao.milestones().firstOrNull { it.id == expected.id } == expected) { "This milestone has changed. Reopen it." }
    require(!select || !completed) { "Choose an unfinished milestone." }
    if (select) dao.milestones().filter { it.outcomeId == expected.outcomeId && it.currentSlot != null }.forEach { dao.saveMilestone(it.copy(currentSlot = null)) }
    dao.saveMilestone(expected.copy(completed = completed, currentSlot = if (select) 1 else if (completed) null else expected.currentSlot))
    validateGrowth(dao.snapshot())
}

suspend fun EmberStore.changeOutcome(expected: OutcomeRecord, completed: Boolean, archived: Boolean = false) = mutate {
    requireActiveTask(expected.taskId)
    require(dao.outcomes().firstOrNull { it.id == expected.id } == expected) { "This roadmap has changed. Reopen it." }
    val active = !completed && !archived
    require(!active || dao.outcomes().none { it.taskId == expected.taskId && it.id != expected.id && it.activeSlot == 1 }) { "Close the other active roadmap before reopening this one." }
    if (!active) dao.milestones().filter { it.outcomeId == expected.id && it.currentSlot != null }.forEach { dao.saveMilestone(it.copy(currentSlot = null)) }
    dao.saveOutcome(expected.copy(completed = completed, archived = archived, activeSlot = if (active) 1 else null))
    validateGrowth(dao.snapshot())
}

/** Save reflection and the task's return point atomically; no daily or milestone credit. */
suspend fun EmberStore.saveWork(expectedSession: SessionRecord, expectedWork: WorkRecord?, work: WorkRecord,
    title: String, note: String, nextStep: String, expectedNextStep: NextStepRecord?) = mutate {
    val session = dao.sessions().firstOrNull { it.id == expectedSession.id } ?: error("Session not found.")
    requireActiveTask(session.taskId)
    require(session.kind == SessionKind.FOCUS && work.sessionId == session.id) { "Choose a focus session." }
    require(session.taskId == expectedSession.taskId && session.title == expectedSession.title && session.note == expectedSession.note && session.startedAtMs == expectedSession.startedAtMs && session.durationMs == expectedSession.durationMs) { "This session has changed. Reopen it before saving." }
    require(dao.workRecords().firstOrNull { it.sessionId == session.id } == expectedWork) { "This work record has changed. Reopen it before saving." }
    require(title.length <= 120 && note.length <= 2000) { "Keep titles within 120 and notes within 2,000 characters." }
    require(work.firstStep == expectedWork?.firstStep.orEmpty() && work.expectedResult == expectedWork?.expectedResult.orEmpty()) { "A session keeps its original starting context." }
    require(work.milestoneId == expectedWork?.milestoneId) { "A session keeps its original milestone." }
    dao.saveSession(session.copy(title = title.trim(), note = note.trim()))
    dao.saveWork(work.copy(savedAtMs = clock().wallMs, revision = UUID.randomUUID().toString()))
    setNextStepLocked(session.taskId, nextStep, expectedNextStep)
    validateGrowth(dao.snapshot())
}
