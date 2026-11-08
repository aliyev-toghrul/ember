package dev.toghrul.ember

import android.content.Intent

data class EmberLaunch(val sessionId: String?, val taskId: String?, val revision: String?, val day: String?)

fun consumeEmberLaunch(intent: Intent): EmberLaunch? {
    val request = EmberLaunch(intent.getStringExtra("sessionId"), intent.getStringExtra("taskId"),
        intent.getStringExtra("startRevision"), intent.getStringExtra("reminderDay"))
    listOf("sessionId", "taskId", "startRevision", "reminderDay").forEach { intent.removeExtra(it) }
    return request.takeIf { it.sessionId != null || it.taskId != null }
}
