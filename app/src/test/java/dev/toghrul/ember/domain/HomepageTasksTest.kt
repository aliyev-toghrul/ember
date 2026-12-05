package dev.toghrul.ember.domain

import org.junit.Assert.*
import org.junit.Test

class HomepageTasksTest {
    private val lists = listOf(
        GoogleTaskListRecord("list-M", "Manage", lastSyncedAtMs = 1),
        GoogleTaskListRecord("list-U", " University ", lastSyncedAtMs = 1),
        GoogleTaskListRecord("list-P", "Projects", lastSyncedAtMs = 1),
        GoogleTaskListRecord("list-W", "Movie Wishlist", lastSyncedAtMs = 1),
    )
    private fun google(id: String, list: String?, deleted: Boolean = false, hidden: Boolean = false, archived: Boolean = false) =
        TaskRecord(id, "Task $id", createdAt = 1, sourceProvider = TaskSourceProvider.GOOGLE_TASKS, externalTaskId = "x-$id",
            externalListId = list, externalDeleted = deleted, externalHidden = hidden, archived = archived)

    @Test fun allowlistIsExactAndOrdered() {
        assertEquals(listOf("Manage", "University", "Projects"), ALLOWED_GOOGLE_TASK_LISTS)
        assertTrue(isAllowedGoogleTaskListTitle(" Manage "))
        // Lenient on case, punctuation, emoji and spacing; never on the word itself.
        listOf("manage", "Projects:", "PROJECTS", " 📁 Projects ", "University.").forEach { assertTrue(it, isAllowedGoogleTaskListTitle(it)) }
        assertEquals("Projects", allowedColumnForListTitle("Projects:"))
        listOf("Movie Wishlist", "Practice & Projects", "Projects 2", "Uni", "").forEach { assertFalse(it, isAllowedGoogleTaskListTitle(it)) }
    }

    @Test fun alwaysThreeColumnsInOrderEvenWhenEmpty() {
        val columns = homepageTaskColumns(emptyList(), emptyList(), emptyList())
        assertEquals(ALLOWED_GOOGLE_TASK_LISTS, columns.map { it.title })
        assertTrue(columns.all { it.tasks.isEmpty() })
    }

    @Test fun googleTasksLandInTheirListColumnAndUnapprovedListsAreExcluded() {
        val tasks = listOf(
            google("m", "list-M"), google("u", "list-U"), google("p", "list-P"),
            google("wish", "list-W"), // Movie Wishlist
            google("stale", "list-gone"), // list row pruned on a later sync
            google("nolist", null),
            google("del", "list-M", deleted = true), google("hid", "list-M", hidden = true), google("arc", "list-M", archived = true),
        )
        val columns = homepageTaskColumns(tasks, lists, emptyList())
        assertEquals(listOf(listOf("m"), listOf("u"), listOf("p")), columns.map { c -> c.tasks.map { it.id } })
        assertEquals(listOf("m", "u", "p"), eligibleGoogleTasks(tasks, lists).map { it.id })
    }

    @Test fun localTasksUseMatchingCategoryCaseInsensitiveAndOthersStayOutOfColumns() {
        val categories = listOf(CategoryRecord("c1", "projects"), CategoryRecord("c2", "MANAGE"), CategoryRecord("c3", "Fitness"))
        val tasks = listOf(
            TaskRecord("l1", "Ship app", categoryId = "c1", createdAt = 1),
            TaskRecord("l2", "Budget", categoryId = "c2", createdAt = 1),
            TaskRecord("l3", "Run", categoryId = "c3", createdAt = 1),
            TaskRecord("l4", "Loose", createdAt = 1),
            TaskRecord("l5", "Old", categoryId = "c1", createdAt = 1, archived = true),
        )
        val columns = homepageTaskColumns(tasks, lists, categories)
        assertEquals(listOf(listOf("l2"), emptyList(), listOf("l1")), columns.map { c -> c.tasks.map { it.id } })
        assertEquals(listOf("l3", "l4"), homepageOtherLocalTasks(tasks, categories).map { it.id })
        // Google tasks never fall into the "other" bucket, even from unapproved lists.
        assertTrue(homepageOtherLocalTasks(listOf(google("wish", "list-W")), categories).isEmpty())
    }
}
