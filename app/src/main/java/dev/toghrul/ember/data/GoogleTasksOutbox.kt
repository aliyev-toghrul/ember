package dev.toghrul.ember.data

import android.content.Context

/** A completion change made in Ember that still has to reach Google Tasks. */
data class PendingCompletion(val externalTaskId: String, val externalListId: String, val completed: Boolean)

/**
 * Durable queue of completion changes for Google Tasks. The latest change per task wins, so a check followed by an
 * undo before the next sync sends only the final state. While a change is pending, sync keeps Ember's local state
 * for that task instead of overwriting it with Google's older state.
 */
interface GoogleTasksOutbox {
    fun put(change: PendingCompletion)
    fun pending(): List<PendingCompletion>
    fun remove(externalTaskId: String)
    fun isPending(externalTaskId: String): Boolean = pending().any { it.externalTaskId == externalTaskId }
    /** Drops every queued change: used when local data is deleted or replaced by a backup. */
    fun clear() = pending().forEach { remove(it.externalTaskId) }
}

class InMemoryGoogleTasksOutbox : GoogleTasksOutbox {
    private val items = linkedMapOf<String, PendingCompletion>()
    @Synchronized override fun put(change: PendingCompletion) { items.remove(change.externalTaskId); items[change.externalTaskId] = change }
    @Synchronized override fun pending(): List<PendingCompletion> = items.values.toList()
    @Synchronized override fun remove(externalTaskId: String) { items.remove(externalTaskId) }
}

/** SharedPreferences-backed outbox: survives restarts, holds only task/list ids and a flag (no task text, no tokens). */
class SharedPrefsGoogleTasksOutbox(context: Context) : GoogleTasksOutbox {
    private val prefs = context.applicationContext.getSharedPreferences("google_tasks_outbox", Context.MODE_PRIVATE)

    // Value format: "<1|0>\t<listId>". Keys are Google task ids.
    @Synchronized override fun put(change: PendingCompletion) {
        prefs.edit().putString(change.externalTaskId, "${if (change.completed) 1 else 0}\t${change.externalListId}").commit()
    }

    @Synchronized override fun pending(): List<PendingCompletion> = prefs.all.mapNotNull { (key, value) ->
        val parts = (value as? String)?.split('\t', limit = 2) ?: return@mapNotNull null
        if (parts.size != 2 || parts[1].isBlank()) return@mapNotNull null
        PendingCompletion(key, parts[1], parts[0] == "1")
    }

    @Synchronized override fun remove(externalTaskId: String) { prefs.edit().remove(externalTaskId).commit() }

    companion object {
        @Volatile private var instance: SharedPrefsGoogleTasksOutbox? = null
        fun get(context: Context): SharedPrefsGoogleTasksOutbox = instance ?: synchronized(this) {
            instance ?: SharedPrefsGoogleTasksOutbox(context).also { instance = it }
        }
    }
}
