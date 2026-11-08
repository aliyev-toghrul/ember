package dev.toghrul.ember.domain

import java.time.LocalDate

fun statistics(task: TaskRecord, completions: List<CompletionRecord>, today: LocalDate): TaskStats {
    val days = completions.asSequence().filter { it.taskId == task.id }
        .map { LocalDate.parse(it.date) }.filter { it <= today }.toSortedSet()
    var best = 0
    var run = 0
    var previous: LocalDate? = null
    for (day in days) {
        run = if (previous?.plusDays(1) == day) run + 1 else 1
        best = maxOf(best, run)
        previous = day
    }
    val done = today in days
    var cursor = if (done) today else today.minusDays(1)
    var current = 0
    while (cursor in days) { current++; cursor = cursor.minusDays(1) }
    return TaskStats(current, best, days.size, done)
}

fun rankTasks(tasks: List<TaskRecord>, completions: List<CompletionRecord>, today: LocalDate, days: Int?): List<RankedTask> {
    require(days == null || days > 0)
    val first = days?.let { today.minusDays(it.toLong() - 1) }
    val grouped = completions.groupBy { it.taskId }
    return tasks.filterNot { it.archived }.map { task ->
        val entries = grouped[task.id].orEmpty()
        val count = entries.map { LocalDate.parse(it.date) }.toSet().count { it <= today && (first == null || it >= first) }
        RankedTask(task, count, statistics(task, entries, today).current)
    }.sortedWith(compareByDescending<RankedTask> { it.count }.thenByDescending { it.current }
        .thenBy { it.task.createdAt }.thenBy { it.task.id })
}
