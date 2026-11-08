package dev.toghrul.ember.data

import dev.toghrul.ember.domain.*
import java.net.URI
import java.time.LocalDate

internal fun validReviewDate(date: String?) {
    if (date == null) return
    require(runCatching { LocalDate.parse(date).toString() == date }.getOrDefault(false)) { "Use a date in YYYY-MM-DD format." }
}
internal fun validArtifact(url: String) {
    require(url.length <= 2048) { "Keep links within 2,048 characters." }
    if (url.isBlank()) return
    require(runCatching { URI(url).let { it.scheme in listOf("http", "https") && !it.host.isNullOrBlank() && it.userInfo == null } }.getOrDefault(false)) { "Use a complete http or https link." }
}
internal fun validateGrowth(s: Snapshot) {
    fun ids(values: List<String>) = values.size <= 100000 && values.all { it.isNotBlank() && it.length <= 128 } && values.distinct().size == values.size
    require(listOf(s.outcomes.map { it.id }, s.milestones.map { it.id }, s.workRecords.map { it.sessionId }, s.recallPrompts.map { it.id }, s.recallAttempts.map { it.id }).all(::ids)) { "Growth records contain invalid or duplicate IDs." }
    require(s.version >= 4 || (s.outcomes.isEmpty() && s.milestones.isEmpty() && s.workRecords.isEmpty() && s.recallPrompts.isEmpty() && s.recallAttempts.isEmpty())) { "Growth records require a v4 backup." }
    val tasks = s.tasks.associateBy { it.id }
    val outcomes = s.outcomes.associateBy { it.id }
    val milestones = s.milestones.associateBy { it.id }
    val sessions = s.sessions.associateBy { it.id }
    val prompts = s.recallPrompts.associateBy { it.id }
    require(s.outcomes.filter { it.activeSlot != null }.map { it.taskId }.distinct().size == s.outcomes.count { it.activeSlot != null }) { "A task has multiple active outcomes." }
    require(s.milestones.filter { it.currentSlot != null }.map { it.outcomeId }.distinct().size == s.milestones.count { it.currentSlot != null }) { "An outcome has multiple current milestones." }
    s.outcomes.forEach { o ->
        require(o.taskId in tasks && o.title.isNotBlank() && o.title.length <= 120) { "Invalid outcome or task." }
        require(if (o.completed || o.archived) o.activeSlot == null else o.activeSlot == 1) { "Invalid outcome state." }
        val children = s.milestones.filter { it.outcomeId == o.id && !it.archived }
        require(!o.completed || (children.isNotEmpty() && children.all { it.completed })) { "Completed outcome has unfinished milestones." }
    }
    s.milestones.forEach { m ->
        val o = outcomes[m.outcomeId]
        require(o != null && m.title.isNotBlank() && m.title.length <= 120 && m.finishCondition.isNotBlank() && m.finishCondition.length <= 1000 && m.position >= 0) { "Invalid milestone." }
        require(m.currentSlot == null || (m.currentSlot == 1 && !m.completed && !m.archived && o.activeSlot == 1)) { "Invalid current milestone." }
    }
    s.workRecords.forEach { w ->
        val session = sessions[w.sessionId]
        require(session?.kind == SessionKind.FOCUS) { "Work must belong to a focus session." }
        require(w.milestoneId == null || outcomes[milestones[w.milestoneId]?.outcomeId]?.taskId == session?.taskId) { "Milestone belongs to another task or is missing." }
        require(w.sourceSessionId == null || sessions[w.sourceSessionId]?.let { it.taskId == session?.taskId && it.kind == SessionKind.FOCUS } == true) { "Notebook source belongs to another task or is missing." }
        require(w.firstStep.length <= 300 && w.expectedResult.length <= 1000 && w.blocker.length <= 2000 && w.independentWork.length <= 2000) { "Work text is too long." }
        require(w.savedAtMs == null || w.savedAtMs >= 0) { "Invalid work timestamp." }
        require(w.revision.isNotBlank() && w.revision.length <= 128) { "Invalid work revision." }
        validArtifact(w.artifactUrl)
    }
    s.recallPrompts.forEach { p ->
        require(sessions[p.sourceSessionId]?.kind == SessionKind.FOCUS) { "Recall source is missing." }
        require(p.question.isNotBlank() && p.question.length <= 500 && p.reference.isNotBlank() && p.reference.length <= 4000) { "Question or reference is empty or too long." }
        require(p.revision.isNotBlank() && p.revision.length <= 128) { "Invalid prompt revision." }
        validReviewDate(p.nextDate)
    }
    s.recallAttempts.forEach { a ->
        require(a.promptId in prompts && a.question.isNotBlank() && a.question.length <= 500 && a.reference.isNotBlank() && a.reference.length <= 4000) { "Invalid recall attempt." }
        require(a.answer.length <= 4000 && (if (a.mental) a.answer.isEmpty() else a.answer.isNotBlank()) && a.reviewedAtMs >= 0) { "An attempt needs a written answer or explicit mental attempt." }
    }
}
