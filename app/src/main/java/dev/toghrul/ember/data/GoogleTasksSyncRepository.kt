package dev.toghrul.ember.data

import dev.toghrul.ember.domain.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

const val GOOGLE_TASKS_PROVIDER = "GOOGLE_TASKS"

/** Default minimum gap between automatic (on open / resume / while open) syncs. */
const val GOOGLE_TASKS_AUTO_SYNC_INTERVAL_MS = 120_000L

/** The incremental cursor is moved back by this much, so a phone clock running ahead of Google's never skips edits. */
private const val CURSOR_OVERLAP_MS = 10 * 60_000L

/**
 * Whether an automatic background sync should run now. False until Google Tasks has synced successfully at least once
 * (never connected), and false within [minIntervalMs] of the last successful sync. A clock that moved backwards
 * (now earlier than the last sync) allows a sync rather than blocking it indefinitely.
 */
fun shouldAutoSyncGoogleTasks(syncState: SyncStateRecord?, nowMs: Long, minIntervalMs: Long = GOOGLE_TASKS_AUTO_SYNC_INTERVAL_MS): Boolean {
    val last = syncState?.lastSyncAtMs ?: return false
    val elapsed = nowMs - last
    return elapsed < 0 || elapsed >= minIntervalMs
}

/** Lets one run in at a time; a second caller is turned away rather than queued. */
class SingleFlight {
    private val running = java.util.concurrent.atomic.AtomicBoolean(false)
    private val _active = kotlinx.coroutines.flow.MutableStateFlow(false)
    val active: kotlinx.coroutines.flow.StateFlow<Boolean> = _active
    fun tryEnter(): Boolean = running.compareAndSet(false, true).also { if (it) _active.value = true }
    fun exit() { running.set(false); _active.value = false }
}

/** Snackbar text for a manual sync; names skipped lists so a misnamed list is easy to spot. */
fun googleSyncMessage(res: GoogleTasksSyncResult.Synced): String {
    val main = when {
        res.listsSynced == 0 -> "No Manage, University or Projects list found in Google Tasks."
        res.notModified && res.pushed == 0 -> "Google Tasks up to date (${res.listsSynced} lists)."
        else -> "Synced ${res.tasksUpserted} tasks from ${res.listsSynced} lists."
    }
    val parts = mutableListOf(main)
    if (res.pushError != null) parts += "Couldn't update Google: ${res.pushError}"
    val skipped = res.skippedListTitles
    if (skipped.isNotEmpty()) parts += "Not synced: " + skipped.take(4).joinToString(", ") + (if (skipped.size > 4) " +${skipped.size - 4} more" else "") + "."
    return parts.joinToString(" ")
}

sealed interface GoogleTasksSyncResult {
    /**
     * [skippedListTitles]: Google lists seen but not synced because they are outside the allowlist.
     * [pushed]: completion changes sent to Google. [pushError]: why a pending change could not be sent (it stays queued).
     */
    data class Synced(
        val listsSynced: Int,
        val tasksUpserted: Int,
        val notModified: Boolean,
        val skippedListTitles: List<String> = emptyList(),
        val pushed: Int = 0,
        val pushError: String? = null,
    ) : GoogleTasksSyncResult
    data class MissingCredentials(val reason: String) : GoogleTasksSyncResult
    data class Failed(val message: String, val retryable: Boolean) : GoogleTasksSyncResult
}

/**
 * Two-way Google Tasks sync, limited to the allowlisted lists (Manage, University, Projects).
 * 1. Push: completion changes made in Ember (queued in [outbox]) are sent to Google (status completed / needsAction).
 * 2. Pull: allowlisted lists are fetched; tasks are upserted and Google's completion state is mirrored as an Ember
 *    completion on the day Google recorded it. A task with a still-pending change keeps Ember's state.
 * Only task status is ever written to Google: titles, notes, dates and lists are never changed, nothing is deleted.
 * Deduplicates by `(GOOGLE_TASKS, externalTaskId)` so a task moved between lists is not duplicated.
 * Never stores OAuth tokens in Room, `sync_state`, the outbox or logs.
 */
class GoogleTasksSyncRepository(
    private val store: EmberStore,
    private val client: GoogleTasksApiClient = GoogleTasksApiClient(),
    private val outbox: GoogleTasksOutbox = InMemoryGoogleTasksOutbox(),
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val clock: () -> Long = { store.clock().wallMs },
) {
    /** Serialized per process, so the foreground app and the background worker never push the same change twice. */
    suspend fun sync(accessToken: String?): GoogleTasksSyncResult = syncLock.withLock { syncLocked(accessToken) }

    private suspend fun syncLocked(accessToken: String?): GoogleTasksSyncResult {
        val nowMs = clock().coerceAtLeast(0L)
        if (accessToken.isNullOrBlank()) {
            val reason = "Google Tasks is not connected. Local tasks remain available offline."
            store.mutate {
                val prev = store.dao.syncState(GOOGLE_TASKS_PROVIDER)
                store.dao.saveSyncState(
                    SyncStateRecord(
                        provider = GOOGLE_TASKS_PROVIDER,
                        cursorUpdatedMin = prev?.cursorUpdatedMin,
                        lastSyncAtMs = prev?.lastSyncAtMs,
                        lastStatus = "NO_CREDENTIALS",
                        lastError = reason,
                    ),
                )
            }
            return GoogleTasksSyncResult.MissingCredentials(reason)
        }

        val (pushed, pushError) = pushPending(accessToken)

        val existingState = store.dao.syncState(GOOGLE_TASKS_PROVIDER)
        val existingLists = store.dao.googleTaskLists().associateBy { it.externalListId }
        suspend fun fail(message: String, retryable: Boolean): GoogleTasksSyncResult {
            val safeMsg = GoogleTasksApiClient.sanitizeSyncError(message)
            store.mutate {
                store.dao.saveSyncState(
                    SyncStateRecord(
                        provider = GOOGLE_TASKS_PROVIDER,
                        cursorUpdatedMin = existingState?.cursorUpdatedMin,
                        lastSyncAtMs = existingState?.lastSyncAtMs,
                        lastStatus = "ERROR",
                        lastError = safeMsg,
                    ),
                )
            }
            return GoogleTasksSyncResult.Failed(safeMsg, retryable)
        }

        val remoteLists = when (val listsResult = client.fetchAllTaskLists(accessToken)) {
            is RemotePageResult.Error -> return fail(listsResult.message, listsResult.retryable)
            RemotePageResult.NotModified -> existingLists.values.map {
                RemoteTaskList(it.externalListId, it.title, it.etag, it.updatedAtMs)
            }
            is RemotePageResult.Ok -> listsResult.items
        }
        // Allowlist boundary: tasks from any other list are never fetched, stored or shown.
        val (allowedLists, skippedLists) = remoteLists.partition { isAllowedGoogleTaskListTitle(it.title) }

        val fetchedByList = linkedMapOf<String, Pair<RemoteTaskList, List<RemoteTask>?>>()
        var allNotModified = allowedLists.isNotEmpty()
        for (list in allowedLists) {
            val cached = existingLists[list.id]
            // A list not cached yet (new, or just renamed into the allowlist) needs a full fetch: its older tasks
            // were never stored and an incremental `updatedMin` query would miss them.
            val updatedMin = if (cached != null) existingState?.cursorUpdatedMin else null
            when (val tasksRes = client.fetchAllTasks(accessToken, list.id, updatedMin, cached?.etag)) {
                is RemotePageResult.Error -> return fail(tasksRes.message, tasksRes.retryable)
                RemotePageResult.NotModified -> fetchedByList[list.id] = list to null
                is RemotePageResult.Ok -> {
                    allNotModified = false
                    fetchedByList[list.id] = list.copy(etag = tasksRes.etag ?: list.etag) to tasksRes.items
                }
            }
        }

        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        var upsertedCount = 0
        store.mutate {
            val listRecords = fetchedByList.values.map { (list, _) ->
                GoogleTaskListRecord(
                    externalListId = list.id,
                    title = list.title.trim().take(256).ifEmpty { "Untitled list" },
                    etag = list.etag?.take(256),
                    updatedAtMs = list.updatedAtMs,
                    lastSyncedAtMs = nowMs,
                )
            }
            // Forget cached lists that are no longer allowlisted (or were removed remotely); their tasks drop off the homepage.
            store.dao.pruneGoogleTaskLists(fetchedByList.keys.toList())
            if (listRecords.isNotEmpty()) store.dao.saveGoogleTaskLists(listRecords)

            for ((_, tasks) in fetchedByList.values) {
                if (tasks == null) continue
                for (remote in tasks) {
                    val existing = store.dao.taskByExternalId(TaskSourceProvider.GOOGLE_TASKS, remote.id)
                    val isTombstone = remote.deleted || remote.hidden
                    val completedOn = completedDate(remote, nowMs)
                    // Never import history: a deleted/hidden task, or one completed before today, that Ember never had.
                    if (existing == null && (isTombstone || (remote.isCompleted && completedOn.isBefore(today)))) continue
                    val safeName = remote.title.trim().take(80).ifEmpty { "Untitled task" }
                    val safeNotes = remote.notes.orEmpty().trim().take(2000)
                    val record = if (existing != null) {
                        existing.copy(
                            name = safeName,
                            description = safeNotes,
                            dueDate = remote.dueDate,
                            externalListId = remote.listId,
                            externalEtag = remote.etag,
                            externalUpdatedAtMs = remote.updatedAtMs,
                            externalDeleted = remote.deleted,
                            externalHidden = remote.hidden,
                            archived = if (isTombstone) true else existing.archived,
                            lastSyncedAtMs = nowMs,
                        )
                    } else {
                        TaskRecord(
                            id = "gtask-${UUID.randomUUID()}",
                            name = safeName,
                            description = safeNotes,
                            categoryId = null,
                            createdAt = remote.updatedAtMs ?: nowMs,
                            icon = 0,
                            accent = 1,
                            archived = false,
                            priority = TaskPriority.MEDIUM.value,
                            dueDate = remote.dueDate,
                            sourceProvider = TaskSourceProvider.GOOGLE_TASKS,
                            externalTaskId = remote.id,
                            externalListId = remote.listId,
                            externalEtag = remote.etag,
                            externalUpdatedAtMs = remote.updatedAtMs,
                            externalDeleted = false,
                            externalHidden = false,
                            lastSyncedAtMs = nowMs,
                        )
                    }
                    store.dao.saveTask(record)
                    upsertedCount++
                    // Mirror Google's completion state unless Ember has a change for this task still waiting to be sent.
                    if (!outbox.isPending(remote.id)) {
                        val doneInEmber = store.dao.completionsForTask(record.id).isNotEmpty()
                        if (remote.isCompleted && !doneInEmber) {
                            store.dao.complete(CompletionRecord(record.id, completedOn.toString(), zone.id))
                        } else if (!remote.isCompleted && doneInEmber) {
                            store.dao.clearCompletions(record.id)
                        }
                    }
                }
            }
            store.dao.saveSyncState(
                SyncStateRecord(
                    provider = GOOGLE_TASKS_PROVIDER,
                    cursorUpdatedMin = Instant.ofEpochMilli((nowMs - CURSOR_OVERLAP_MS).coerceAtLeast(0L)).toString(),
                    lastSyncAtMs = nowMs,
                    lastStatus = if (allNotModified && pushed == 0) "NOT_MODIFIED" else "OK",
                    lastError = pushError,
                ),
            )
        }
        return GoogleTasksSyncResult.Synced(
            allowedLists.size, upsertedCount, allNotModified,
            skippedLists.map { it.title.trim().take(60) }.filter { it.isNotEmpty() },
            pushed, pushError,
        )
    }

    /** Sends queued completion changes. Returns how many were applied and the first error (changes stay queued). */
    private suspend fun pushPending(accessToken: String): Pair<Int, String?> {
        var pushed = 0
        var error: String? = null
        for (change in outbox.pending()) {
            val task = store.dao.taskByExternalId(TaskSourceProvider.GOOGLE_TASKS, change.externalTaskId)
            // The task may have moved to another list since the change was queued.
            val listId = task?.externalListId ?: change.externalListId
            when (val res = client.setTaskCompleted(accessToken, listId, change.externalTaskId, change.completed)) {
                is RemoteWriteResult.Ok -> {
                    outbox.remove(change.externalTaskId)
                    pushed++
                    if (task != null) store.mutate {
                        store.dao.taskByExternalId(TaskSourceProvider.GOOGLE_TASKS, change.externalTaskId)?.let {
                            store.dao.saveTask(it.copy(externalEtag = res.etag ?: it.externalEtag, externalUpdatedAtMs = res.updatedAtMs ?: it.externalUpdatedAtMs))
                        }
                    }
                }
                RemoteWriteResult.Gone -> outbox.remove(change.externalTaskId)
                is RemoteWriteResult.Error -> {
                    if (error == null) error = GoogleTasksApiClient.sanitizeSyncError(res.message)
                    // A malformed request will never succeed; drop it. Auth, permission and network errors stay queued.
                    if (res.statusCode == 400) outbox.remove(change.externalTaskId)
                    if (res.statusCode == 401 || res.statusCode == 403) break
                }
            }
        }
        return pushed to error
    }

    private fun completedDate(remote: RemoteTask, nowMs: Long): LocalDate =
        Instant.ofEpochMilli(remote.completedAtMs ?: remote.updatedAtMs ?: nowMs).atZone(zone).toLocalDate()

    companion object {
        private val syncLock = Mutex()
    }
}
