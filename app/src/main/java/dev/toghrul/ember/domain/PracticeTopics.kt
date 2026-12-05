package dev.toghrul.ember.domain

/**
 * The practice topic a task feeds: the text before the first ':' ("ML: Learn XGBoost" → "ML").
 * Without a ':' (or with nothing before it) the whole task name is the topic. Spacing is normalised; matching
 * across tasks ignores case, so "ml:" and "ML :" land in the same pool.
 */
fun practiceTopic(taskName: String): String {
    val colon = taskName.indexOf(':')
    val head = if (colon > 0) taskName.substring(0, colon).trim() else ""
    return head.ifEmpty { taskName.trim() }.replace(Regex("\\s+"), " ").ifEmpty { "Untitled" }
}

/** Recorded focus time for one topic across every task (local or Google, open or archived) that shares it. */
data class TopicPool(val topic: String, val totalMs: Long, val sessions: Int, val taskIds: List<String>) {
    val hours: Double get() = totalMs / 3_600_000.0
    val shareOfPool: Double get() = totalMs / (PRACTICE_POOL_HOURS * 3_600_000.0)
}

/**
 * Lifetime focus time grouped by [practiceTopic], largest first. Breaks are excluded. Sessions whose task no longer
 * exists keep a pool of their own ("Removed task"). The shown spelling of a topic is the one from the task with the
 * most recorded time.
 */
fun topicPools(sessions: List<SessionRecord>, tasks: List<TaskRecord>, now: ClockReading): List<TopicPool> {
    val names = tasks.associate { it.id to it.name }
    return practicePools(sessions, now)
        .groupBy { pool -> names[pool.taskId]?.let { practiceTopic(it).lowercase() } ?: "\u0000removed:${pool.taskId}" }
        .map { (_, members) ->
            val lead = members.maxBy { it.totalMs }
            TopicPool(
                topic = names[lead.taskId]?.let(::practiceTopic) ?: "Removed task",
                totalMs = members.sumOf { it.totalMs },
                sessions = members.sumOf { it.sessions },
                taskIds = members.map { it.taskId },
            )
        }
        .sortedWith(compareByDescending<TopicPool> { it.totalMs }.thenBy { it.topic.lowercase() })
}
