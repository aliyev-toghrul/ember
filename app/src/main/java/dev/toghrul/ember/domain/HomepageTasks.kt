package dev.toghrul.ember.domain

/** The only Google Tasks lists Ember syncs and shows, in homepage column order. */
val ALLOWED_GOOGLE_TASK_LISTS: List<String> = listOf("Manage", "University", "Projects")

/** Lowercase, letters/digits/spaces only, single spaces: "Projects:", " projects ", "📁 Projects" all become "projects". */
private fun normalizeListTitle(title: String): String =
    title.lowercase().filter { it.isLetterOrDigit() || it.isWhitespace() }.trim().replace(Regex("\\s+"), " ")

/** The homepage column a Google list belongs to, matched leniently on its name; null when not allowlisted. */
fun allowedColumnForListTitle(title: String): String? {
    val key = normalizeListTitle(title)
    return ALLOWED_GOOGLE_TASK_LISTS.firstOrNull { normalizeListTitle(it) == key }
}

fun isAllowedGoogleTaskListTitle(title: String): Boolean = allowedColumnForListTitle(title) != null

data class HomepageTaskColumn(val title: String, val tasks: List<TaskRecord>)

/** Column title for a Google task, or null when it must not appear (tombstoned, archived, or from a list outside the allowlist). */
private fun googleColumn(task: TaskRecord, listsById: Map<String, GoogleTaskListRecord>): String? {
    if (task.archived || task.externalDeleted || task.externalHidden) return null
    val title = listsById[task.externalListId]?.title ?: return null
    return allowedColumnForListTitle(title)
}

/** Column title for a local task whose category name matches a column (case-insensitive), else null. */
private fun localColumn(task: TaskRecord, categoriesById: Map<String, CategoryRecord>): String? {
    if (task.archived) return null
    val name = categoriesById[task.categoryId]?.name?.trim() ?: return null
    return ALLOWED_GOOGLE_TASK_LISTS.firstOrNull { it.equals(name, ignoreCase = true) }
}

/** Google tasks that belong to an allowlisted, still-synced list. Unapproved or stale cached tasks are excluded. */
fun eligibleGoogleTasks(tasks: List<TaskRecord>, googleTaskLists: List<GoogleTaskListRecord>): List<TaskRecord> {
    val listsById = googleTaskLists.associateBy { it.externalListId }
    return tasks.filter { it.sourceProvider == TaskSourceProvider.GOOGLE_TASKS && googleColumn(it, listsById) != null }
}

/**
 * Always exactly three columns, in [ALLOWED_GOOGLE_TASK_LISTS] order; empty columns stay present.
 * Google tasks are one-off: once completed (any completion record) they show, checked, only on the day they were
 * completed ([today], ISO date) and drop off afterwards. Local tasks are daily habits and are always shown.
 */
fun homepageTaskColumns(
    tasks: List<TaskRecord>,
    googleTaskLists: List<GoogleTaskListRecord>,
    categories: List<CategoryRecord>,
    completions: List<CompletionRecord> = emptyList(),
    today: String? = null,
): List<HomepageTaskColumn> {
    val listsById = googleTaskLists.associateBy { it.externalListId }
    val categoriesById = categories.associateBy { it.id }
    val completionDays = completions.groupBy({ it.taskId }, { it.date })
    val byColumn = tasks.groupBy { task ->
        when (task.sourceProvider) {
            TaskSourceProvider.GOOGLE_TASKS -> googleColumn(task, listsById)?.takeIf {
                val days = completionDays[task.id] ?: return@takeIf true
                today != null && today in days
            }
            TaskSourceProvider.LOCAL -> localColumn(task, categoriesById)
        }
    }
    return ALLOWED_GOOGLE_TASK_LISTS.map { HomepageTaskColumn(it, byColumn[it].orEmpty()) }
}

/** Active local tasks that fit no column (uncategorized or another category). Google tasks never land here. */
fun homepageOtherLocalTasks(tasks: List<TaskRecord>, categories: List<CategoryRecord>): List<TaskRecord> {
    val categoriesById = categories.associateBy { it.id }
    return tasks.filter { it.sourceProvider == TaskSourceProvider.LOCAL && !it.archived && localColumn(it, categoriesById) == null }
}
