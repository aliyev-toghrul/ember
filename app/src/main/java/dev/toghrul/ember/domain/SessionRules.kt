package dev.toghrul.ember.domain

fun remainingMillis(session: SessionRecord, now: ClockReading): Long = when (session.status) {
    SessionStatus.RUNNING -> if (session.bootCount == now.bootCount && session.segmentElapsedMs != null) {
        session.remainingMs - (now.elapsedMs - session.segmentElapsedMs).coerceAtLeast(0)
    } else (session.deadlineWallMs ?: now.wallMs) - now.wallMs
    SessionStatus.PAUSED -> session.remainingMs
    else -> session.remainingMs
}.coerceIn(0, session.durationMs)

fun elapsedMillis(session: SessionRecord, now: ClockReading): Long = session.durationMs - remainingMillis(session, now)

fun notebookEntries(taskId: String, sessions: List<SessionRecord>): List<SessionRecord> = sessions
    .filter { it.taskId == taskId && it.kind == SessionKind.FOCUS && (it.title.isNotBlank() || it.note.isNotBlank()) }
    .sortedWith(compareByDescending<SessionRecord> { it.startedAtMs }.thenBy { it.id })

fun focusSessionForRoute(requestedId: String?, sessions: List<SessionRecord>): SessionRecord? =
    if(requestedId != null) sessions.firstOrNull { it.id == requestedId }
    else sessions.firstOrNull { it.activeSlot != null }
        ?: sessions.filter { it.status == SessionStatus.FINISHED && !it.reviewed }.maxByOrNull { it.startedAtMs }

fun focusRouteKey(requestedId: String?, sessions: List<SessionRecord>): String =
    "focus:${requestedId ?: focusSessionForRoute(null,sessions)?.id ?: "pending"}"
