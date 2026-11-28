package dev.toghrul.ember.domain

fun validateFocusMinutes(minutes: Int) {
    require(minutes in 1..MAX_SESSION_MINUTES) { "Choose a duration from 1 to $MAX_SESSION_MINUTES minutes." }
}
fun validateRating(rating: Int) { require(rating in 1..5) { "Ratings run from 1 to 5." } }

fun computeActiveDurationMs(startedAtMs: Long, endedAtMs: Long, breakMs: Long): Long =
    (endedAtMs - startedAtMs - breakMs).coerceAtLeast(0)

/** Time left on a countdown. A stopwatch has no target, so its stored value is returned unchanged. */
fun remainingMillis(session: SessionRecord, now: ClockReading): Long {
    if (session.timingMode != TimingMode.COUNTDOWN) return session.remainingMs
    val left = if (session.status != SessionStatus.RUNNING) session.remainingMs
    else if (session.bootCount == now.bootCount && session.segmentElapsedMs != null) {
        session.remainingMs - (now.elapsedMs - session.segmentElapsedMs).coerceAtLeast(0)
    } else (session.deadlineWallMs ?: now.wallMs) - now.wallMs
    return left.coerceIn(0, session.durationMs)
}

/**
 * Recorded active time, excluding pauses. For a running stopwatch, `activeDurationMs` holds the time up to the last
 * checkpoint and `deadlineWallMs` holds that checkpoint's wall time, used only if the device rebooted since.
 */
fun elapsedMillis(session: SessionRecord, now: ClockReading): Long = when {
    session.timingMode == TimingMode.OPEN_STOPWATCH -> {
        val base = session.activeDurationMs ?: 0
        if (session.status != SessionStatus.RUNNING) base
        else base + (if (session.bootCount == now.bootCount && session.segmentElapsedMs != null) now.elapsedMs - session.segmentElapsedMs
            else now.wallMs - (session.deadlineWallMs ?: now.wallMs)).coerceAtLeast(0)
    }
    session.activeSlot != null -> session.durationMs - remainingMillis(session, now)
    else -> session.activeDurationMs ?: (session.durationMs - session.remainingMs)
}

fun notebookEntries(taskId: String, sessions: List<SessionRecord>): List<SessionRecord> = sessions
    .filter { it.taskId == taskId && it.kind == SessionKind.FOCUS && (it.title.isNotBlank() || it.note.isNotBlank()) }
    .sortedWith(compareByDescending<SessionRecord> { it.startedAtMs }.thenBy { it.id })

fun focusSessionForRoute(requestedId: String?, sessions: List<SessionRecord>): SessionRecord? =
    if(requestedId != null) sessions.firstOrNull { it.id == requestedId }
    else sessions.firstOrNull { it.activeSlot != null }
        ?: sessions.filter { it.status == SessionStatus.FINISHED && !it.reviewed }.maxByOrNull { it.startedAtMs }

fun focusRouteKey(requestedId: String?, sessions: List<SessionRecord>): String =
    "focus:${requestedId ?: focusSessionForRoute(null,sessions)?.id ?: "pending"}"
