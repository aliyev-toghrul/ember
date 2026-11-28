package dev.toghrul.ember.data

import android.content.Context
import dev.toghrul.ember.reminders.EmberRuntime
import dev.toghrul.ember.reminders.ReconcileReason
import android.os.SystemClock
import android.provider.Settings
import androidx.room.Room
import androidx.room.withTransaction
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.*
import java.util.UUID

sealed interface SessionCommand {
    data class Start(val taskId: String, val minutes: Int, val milestoneId: String? = null, val firstStep: String? = null, val expectedResult: String? = null) : SessionCommand
    data class StartReminder(val taskId: String, val revision: String, val day: String) : SessionCommand
    data class StartBreak(val taskId: String) : SessionCommand
    data class Pause(val id: String, val generation: String) : SessionCommand
    data class Resume(val id: String, val generation: String) : SessionCommand
    data class Cancel(val id: String, val generation: String) : SessionCommand
    data class Expire(val id: String, val generation: String) : SessionCommand
    data class SaveNote(val id: String, val title: String, val text: String, val expectedTitle: String? = null, val expectedNote: String? = null) : SessionCommand
    data class Review(val id: String, val completeToday: Boolean) : SessionCommand
}
sealed interface CommandResult {
    data object Applied : CommandResult
    data object Ignored : CommandResult
    data class Failed(val message: String) : CommandResult
    data class Conflict(val activeId: String) : CommandResult
}

fun androidClock(context: Context) = ClockReading(System.currentTimeMillis(), SystemClock.elapsedRealtime(),
    Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1))

class EmberStore internal constructor(val db: EmberDatabase, val clock: () -> ClockReading) {
    val dao = db.dao()
    internal val mutex = Mutex()
    internal var changed: suspend () -> Unit = {}
    internal fun date(now: ClockReading) = Instant.ofEpochMilli(now.wallMs).atZone(ZoneId.systemDefault()).toLocalDate().toString()
    internal suspend fun prefs(taskId: String) = dao.preferences().firstOrNull { it.taskId == taskId } ?: TaskPreferencesRecord(taskId)

    suspend fun <T> mutate(block: suspend () -> T): T = mutex.withLock {
        val result = db.withTransaction { block() }
        changed()
        result
    }
    private suspend fun suppress(taskId: String, now: ClockReading) {
        dao.savePreferences(prefs(taskId).copy(suppressedDate = date(now), followUpAtMs = null))
    }
    suspend fun dispatch(command: SessionCommand, now: ClockReading = clock()): CommandResult = mutate {
        when (command) {
            is SessionCommand.Start, is SessionCommand.StartBreak, is SessionCommand.StartReminder -> {
                val taskId = when (command) { is SessionCommand.Start -> command.taskId; is SessionCommand.StartBreak -> command.taskId; is SessionCommand.StartReminder -> command.taskId; else -> error("Unexpected start") }
                if (command is SessionCommand.StartReminder) {
                    val p = prefs(taskId)
                    if (!p.reminderEnabled || p.revision != command.revision || command.day != date(now) || p.suppressedDate == command.day || dao.completions().any { it.taskId == taskId && it.date == command.day }) return@mutate CommandResult.Ignored
                }
                require(dao.tasks().any { it.id == taskId && !it.archived }) { "This task is no longer active." }
                val active = dao.sessions().firstOrNull { it.activeSlot != null }
                if (active != null) return@mutate CommandResult.Conflict(active.id)
                val isBreak = command is SessionCommand.StartBreak
                val minutes = when(command) { is SessionCommand.Start -> command.minutes; is SessionCommand.StartReminder -> prefs(taskId).focusMinutes; else -> 10 }
                validateFocusMinutes(minutes)
                val duration = minutes * 60_000L
                val sessionId = UUID.randomUUID().toString()
                dao.saveSession(SessionRecord(sessionId, taskId, kind = if (isBreak) SessionKind.BREAK else SessionKind.FOCUS,
                    durationMs = duration, remainingMs = duration, startedAtMs = now.wallMs, segmentElapsedMs = now.elapsedMs,
                    bootCount = now.bootCount, deadlineWallMs = now.wallMs + duration))
                if (!isBreak) {
                    val start = command as? SessionCommand.Start
                    val milestone = start?.milestoneId?.let { id -> dao.milestones().firstOrNull { it.id == id } ?: error("Milestone not found.") }
                    if (milestone != null) require(dao.outcomes().any { it.id == milestone.outcomeId && it.taskId == taskId && it.activeSlot == 1 } && !milestone.completed && !milestone.archived) { "Choose an active milestone for this task." }
                    val work = WorkRecord(sessionId, milestone?.id, start?.firstStep ?: currentNextStep(taskId, dao.nextSteps())?.text.orEmpty(), start?.expectedResult ?: milestone?.finishCondition.orEmpty())
                    require(work.firstStep.length <= 300 && work.expectedResult.length <= 1000) { "Starting context is too long." }
                    dao.saveWork(work)
                    suppress(taskId, now)
                }
                CommandResult.Applied
            }
            is SessionCommand.SaveNote -> {
                require(command.title.length <= 120 && command.text.length <= 2000) { "Keep titles within 120 and notes within 2,000 characters." }
                val s = dao.sessions().firstOrNull { it.id == command.id } ?: return@mutate CommandResult.Ignored
                requireActiveTask(s.taskId)
                require((command.expectedTitle == null || s.title == command.expectedTitle) && (command.expectedNote == null || s.note == command.expectedNote)) { "This Notebook entry changed. Reload it before saving." }
                require(!s.reviewed && s.kind == SessionKind.FOCUS) { "This notebook entry is read-only." }
                dao.saveSession(s.copy(title = command.title, note = command.text))
                CommandResult.Applied
            }
            is SessionCommand.Review -> {
                val s = dao.sessions().firstOrNull { it.id == command.id } ?: return@mutate CommandResult.Ignored
                if (s.reviewed || s.status != SessionStatus.FINISHED) return@mutate CommandResult.Ignored
                if (command.completeToday && s.kind == SessionKind.FOCUS) {
                    require(dao.tasks().any { it.id == s.taskId && !it.archived }) { "This task is archived." }
                    dao.complete(CompletionRecord(s.taskId, date(now), ZoneId.systemDefault().id))
                    suppress(s.taskId, now)
                }
                dao.saveSession(s.copy(reviewed = true))
                CommandResult.Applied
            }
            else -> {
                val pair = when (command) {
                    is SessionCommand.Pause -> command.id to command.generation
                    is SessionCommand.Resume -> command.id to command.generation
                    is SessionCommand.Cancel -> command.id to command.generation
                    is SessionCommand.Expire -> command.id to command.generation
                    else -> error("Unsupported command")
                }
                val s = dao.sessions().firstOrNull { it.id == pair.first && it.generation == pair.second && it.activeSlot != null }
                    ?: return@mutate CommandResult.Ignored
                val remaining = remainingMillis(s, now)
                val next = when (command) {
                    is SessionCommand.Pause -> if (s.status == SessionStatus.RUNNING && remaining > 0) s.copy(status = SessionStatus.PAUSED, remainingMs = remaining, segmentElapsedMs = null, deadlineWallMs = null) else return@mutate CommandResult.Ignored
                    is SessionCommand.Resume -> if (s.status == SessionStatus.PAUSED) s.copy(status = SessionStatus.RUNNING, segmentElapsedMs = now.elapsedMs, bootCount = now.bootCount, deadlineWallMs = now.wallMs + remaining) else return@mutate CommandResult.Ignored
                    is SessionCommand.Cancel -> s.copy(status = SessionStatus.CANCELLED, remainingMs = remaining, activeSlot = null, endedAtMs = now.wallMs, reviewed = true)
                    is SessionCommand.Expire -> if (s.status == SessionStatus.RUNNING && remaining == 0L) s.copy(status = SessionStatus.FINISHED, remainingMs = 0, activeSlot = null, endedAtMs = now.wallMs) else return@mutate CommandResult.Ignored
                    else -> error("Unsupported transition")
                }
                dao.saveSession(next.copy(generation = UUID.randomUUID().toString()))
                CommandResult.Applied
            }
        }
    }
    suspend fun savePreferences(taskId: String, minutes: Int, reminderMinute: Int?, enabled: Boolean) = mutate {
        validateFocusMinutes(minutes)
        require(reminderMinute == null || reminderMinute in 0..1439) { "Choose a valid reminder time." }
        require(!enabled || reminderMinute != null) { "Choose a reminder time." }
        require(dao.tasks().any { it.id == taskId && !it.archived }) { "Task is not active." }
        val p = prefs(taskId)
        val next = if (enabled) nextReminder(LocalTime.ofSecondOfDay(reminderMinute!!.toLong() * 60), Instant.ofEpochMilli(clock().wallMs), ZoneId.systemDefault()).toEpochMilli() else null
        dao.savePreferences(p.copy(focusMinutes = minutes, reminderMinuteOfDay = reminderMinute, reminderEnabled = enabled,
            revision = UUID.randomUUID().toString(), nextReminderAtMs = next, followUpAtMs = null))
    }
    suspend fun skipToday(taskId: String) = mutate { suppress(taskId, clock()) }
    suspend fun setCompleted(taskId: String, completed: Boolean) = mutate {
        require(dao.tasks().any { it.id == taskId && !it.archived }) { "This task is no longer active." }
        if (completed) { dao.complete(CompletionRecord(taskId, date(clock()), ZoneId.systemDefault().id)); suppress(taskId, clock()) }
        else dao.undo(taskId, date(clock()))
    }
    suspend fun setNextStep(taskId: String, text: String, expected: NextStepRecord?) = mutate { setNextStepLocked(taskId, text, expected) }
    internal suspend fun setNextStepLocked(taskId: String, text: String, expected: NextStepRecord?) {
        require(text.length <= MAX_NEXT_STEP_LENGTH) { "Keep the next step within 300 characters." }
        require(dao.tasks().any { it.id == taskId && !it.archived }) { "This task is no longer active." }
        val current = currentNextStep(taskId, dao.nextSteps())
        require(current == expected) { "This next step has changed. Reopen it before saving." }
        val clean = text.trim()
        if (clean == current?.text.orEmpty()) return
        val now = clock().wallMs
        if (current != null) dao.saveNextStep(current.copy(closedAtMs = now, activeSlot = null))
        if (clean.isNotEmpty()) dao.saveNextStep(NextStepRecord(UUID.randomUUID().toString(), taskId, clean, now))
    }
    suspend fun finishNextStep(expected: NextStepRecord) = mutate {
        require(dao.tasks().any { it.id == expected.taskId && !it.archived }) { "This task is no longer active." }
        val current = currentNextStep(expected.taskId, dao.nextSteps())
        require(current == expected) { "This next step has changed. Open it again before marking it done." }
        dao.saveNextStep(expected.copy(closedAtMs = clock().wallMs, completed = true, activeSlot = null))
    }
    suspend fun archive(taskId: String, archived: Boolean) = mutate {
        val task = dao.tasks().firstOrNull { it.id == taskId } ?: throw IllegalArgumentException("Task not found.")
        if (archived) dao.sessions().filter { it.taskId == taskId && it.activeSlot != null }.forEach {
            dao.saveSession(it.copy(status = SessionStatus.CANCELLED, remainingMs = remainingMillis(it, clock()), activeSlot = null, endedAtMs = clock().wallMs, reviewed = true, generation = UUID.randomUUID().toString()))
        }
        dao.saveTask(task.copy(archived = archived))
        if (archived) dao.savePreferences(prefs(taskId).copy(reminderEnabled = false, nextReminderAtMs = null, followUpAtMs = null, revision = UUID.randomUUID().toString()))
    }
    suspend fun snapshot(): Snapshot = mutex.withLock {
        db.withTransaction {
            val now = clock()
            dao.snapshot().copy(sessions = dao.sessions().map {
                it.copy(remainingMs = remainingMillis(it, now), segmentElapsedMs = null, deadlineWallMs = null, bootCount = -1)
            })
        }
    }
    suspend fun restore(snapshot: Snapshot) {
        BackupCodec.validate(snapshot)
        mutate {
            val nowWallMs = clock().wallMs
            val normalized = snapshot.copy(
                version = CURRENT_BACKUP_VERSION,
                sessions = snapshot.sessions.map {
                    val active = it.activeSlot != null
                    val normalizedActiveMs = if (snapshot.version < CURRENT_BACKUP_VERSION && it.activeDurationMs == null) {
                        if (active || it.status == SessionStatus.FINISHED || it.status == SessionStatus.CANCELLED || it.status == SessionStatus.INTERRUPTED) {
                            (it.durationMs - it.remainingMs).coerceAtLeast(0L)
                        } else {
                            null
                        }
                    } else {
                        it.activeDurationMs
                    }
                    it.copy(
                        status = if (active) SessionStatus.INTERRUPTED else it.status,
                        activeSlot = null,
                        endedAtMs = if (active) nowWallMs else it.endedAtMs,
                        segmentElapsedMs = null,
                        deadlineWallMs = null,
                        generation = UUID.randomUUID().toString(),
                        alertClaimed = true,
                        reviewed = true,
                        activeDurationMs = normalizedActiveMs,
                    )
                },
                preferences = snapshot.preferences.map {
                    it.copy(
                        reminderEnabled = false,
                        nextReminderAtMs = null,
                        followUpAtMs = null,
                        revision = UUID.randomUUID().toString(),
                        deliveryDate = null,
                        deliveredCount = 0,
                        suppressedDate = null,
                    )
                },
            )
            dao.restore(normalized)
        }
    }
    companion object {
        @Volatile private var instance: EmberStore? = null
        fun get(context: Context): EmberStore = instance ?: synchronized(this) {
            instance ?: EmberStore(Room.databaseBuilder(context.applicationContext, EmberDatabase::class.java, "ember.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6).build()) { androidClock(context.applicationContext) }.also { store -> store.changed = { EmberRuntime.reconcileLocked(context.applicationContext, store, ReconcileReason.MUTATION) }; instance = store }
        }
    }
}
