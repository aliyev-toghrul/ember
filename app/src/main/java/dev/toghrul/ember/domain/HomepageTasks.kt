package dev.toghrul.ember.domain

/** The only Google Tasks lists Ember syncs and shows, in homepage column order. */
val ALLOWED_GOOGLE_TASK_LISTS: List<String> = listOf("Manage", "University", "Projects")

fun isAllowedGoogleTaskListTitle(title: String): Boolean = title.trim() in ALLOWED_GOOGLE_TASK_LISTS

data class HomepageTaskColumn(val title: String, val tasks: List<TaskRecord>)

/** Column title for a Google task, or null when it must not appear (tombstoned, archived, or from a list outside the allowlist). */
private fun googleColumn(task: TaskRecord, listsById: Map<String, GoogleTaskListRecord>): String? {
    if (task.archived || task.externalDeleted || task.externalHidden) return null
    val title = listsById[task.externalListId]?.title?.trim() ?: return null
    return title.takeIf { it in ALLOWED_GOOGLE_TASK_LISTS }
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

/** Always exactly three columns, in [ALLOWED_GOOGLE_TASK_LISTS] order; empty columns stay present. */
fun homepageTaskColumns(
    tasks: List<TaskRecord>,
    googleTaskLists: List<GoogleTaskListRecord>,
    categories: List<CategoryRecord>,
): List<HomepageTaskColumn> {
    val listsById = googleTaskLists.associateBy { it.externalListId }
    val categoriesById = categories.associateBy { it.id }
    val byColumn = tasks.groupBy { task ->
        when (task.sourceProvider) {
            TaskSourceProvider.GOOGLE_TASKS -> googleColumn(task, listsById)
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
