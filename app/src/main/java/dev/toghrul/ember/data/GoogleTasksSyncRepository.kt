package dev.toghrul.ember.data

import dev.toghrul.ember.domain.*
import java.time.Instant
import java.util.UUID

const val GOOGLE_TASKS_PROVIDER = "GOOGLE_TASKS"

/** Default minimum gap between automatic (on open / resume) syncs. */
const val GOOGLE_TASKS_AUTO_SYNC_INTERVAL_MS = 120_000L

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
        res.notModified -> "Google Tasks up to date (${res.listsSynced} lists)."
        else -> "Synced ${res.tasksUpserted} tasks from ${res.listsSynced} lists."
    }
    val skipped = res.skippedListTitles
    if (skipped.isEmpty()) return main
    val names = skipped.take(4).joinToString(", ") + if (skipped.size > 4) " +${skipped.size - 4} more" else ""
    return "$main Not synced: $names."
}

sealed interface GoogleTasksSyncResult {
    /** [skippedListTitles]: Google lists seen but not synced because they are outside the allowlist. */
    data class Synced(val listsSynced: Int, val tasksUpserted: Int, val notModified: Boolean, val skippedListTitles: List<String> = emptyList()) : GoogleTasksSyncResult
    data class MissingCredentials(val reason: String) : GoogleTasksSyncResult
    data class Failed(val message: String, val retryable: Boolean) : GoogleTasksSyncResult
}

/**
 * Read-only Google Tasks synchronizer.
 * - Never writes back to Google Tasks (GET only via [GoogleTasksApiClient]).
 * - Deduplicates globally by `(TaskSourceProvider.GOOGLE_TASKS, externalTaskId)` so moving a task
 *   between lists updates `externalListId` without creating duplicates.
 * - Never stores OAuth tokens or raw secrets in Room or `sync_state`.
 */
class GoogleTasksSyncRepository(
    private val store: EmberStore,
    private val client: GoogleTasksApiClient = GoogleTasksApiClient(),
    private val clock: () -> Long = { store.clock().wallMs },
) {
    suspend fun syncReadOnly(accessToken: String?): GoogleTasksSyncResult {
        val nowMs = clock().coerceAtLeast(0L)
        if (accessToken.isNullOrBlank()) {
            val reason = "Google Tasks OAuth credentials are not configured. Local tasks remain available offline."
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

        val existingState = store.dao.syncState(GOOGLE_TASKS_PROVIDER)
        val existingLists = store.dao.googleTaskLists().associateBy { it.externalListId }
        val listsResult = client.fetchAllTaskLists(accessToken)
        val remoteLists = when (listsResult) {
            is RemotePageResult.Error -> {
                val safeMsg = GoogleTasksApiClient.sanitizeSyncError(listsResult.message)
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
                return GoogleTasksSyncResult.Failed(safeMsg, listsResult.retryable)
            }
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
                is RemotePageResult.Error -> {
                    val safeMsg = GoogleTasksApiClient.sanitizeSyncError(tasksRes.message)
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
                    return GoogleTasksSyncResult.Failed(safeMsg, tasksRes.retryable)
                }
                RemotePageResult.NotModified -> {
                    fetchedByList[list.id] = list to null
                }
                is RemotePageResult.Ok -> {
                    allNotModified = false
                    val updatedList = list.copy(etag = tasksRes.etag ?: list.etag)
                    fetchedByList[list.id] = updatedList to tasksRes.items
                }
            }
        }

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
                    val safeName = remote.title.trim().take(80).ifEmpty { "Untitled task" }
                    val safeNotes = remote.notes.orEmpty().trim().take(2000)
                    val isTombstone = remote.deleted || remote.hidden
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
                            archived = isTombstone,
                            priority = TaskPriority.MEDIUM.value,
                            dueDate = remote.dueDate,
                            sourceProvider = TaskSourceProvider.GOOGLE_TASKS,
                            externalTaskId = remote.id,
                            externalListId = remote.listId,
                            externalEtag = remote.etag,
                            externalUpdatedAtMs = remote.updatedAtMs,
                            externalDeleted = remote.deleted,
                            externalHidden = remote.hidden,
                            lastSyncedAtMs = nowMs,
                        )
                    }
                    store.dao.saveTask(record)
                    upsertedCount++
                }
            }
            store.dao.saveSyncState(
                SyncStateRecord(
                    provider = GOOGLE_TASKS_PROVIDER,
                    cursorUpdatedMin = Instant.ofEpochMilli(nowMs).toString(),
                    lastSyncAtMs = nowMs,
                    lastStatus = if (allNotModified) "NOT_MODIFIED" else "OK",
                    lastError = null,
                ),
            )
        }
        return GoogleTasksSyncResult.Synced(allowedLists.size, upsertedCount, allNotModified,
            skippedLists.map { it.title.trim().take(60) }.filter { it.isNotEmpty() })
    }
}
