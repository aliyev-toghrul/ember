package dev.toghrul.ember

import android.app.Application
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.compose.runtime.key
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.data.EmberStore
import dev.toghrul.ember.data.EmberViewModel
import dev.toghrul.ember.domain.CompletionRecord
import dev.toghrul.ember.domain.TaskRecord
import dev.toghrul.ember.domain.currentNextStep
import dev.toghrul.ember.domain.SessionStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.robolectric.Shadows.shadowOf
import java.time.Duration
import java.time.LocalDate
import java.util.TimeZone
import org.junit.rules.ErrorCollector
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowDialog
import dev.toghrul.ember.ui.EmberTheme

@OptIn(ExperimentalComposeUiApi::class)
class NavigationScenarios(private val controller: ActivityController<MainActivity>, private val errors: ErrorCollector,
                          private val snapshot: (View, String) -> Unit = { _, _ -> }) {
    private val frame by lazy { android.graphics.Bitmap.createBitmap(786,1704,android.graphics.Bitmap.Config.ARGB_8888) }
    private val activity get() = controller.get()

    fun verify() {
        errors.checkSucceeds(java.util.concurrent.Callable { nextNewTaskStartsWithAnEmptyFormAfterCreatingOne() })
        errors.checkSucceeds(java.util.concurrent.Callable { openingTaskNotificationWhileOnDetailsStillAllowsBackToDashboard() })
        errors.checkSucceeds(java.util.concurrent.Callable { reopeningTaskOnANewDayShowsThatDaysNote() })
        errors.checkSucceeds(java.util.concurrent.Callable { missedTaskCardAndDetailResetWhileAnotherTaskContinues() })
        errors.checkSucceeds(java.util.concurrent.Callable { nextStepConnectsTaskAndFocusWithoutAwardingStreak() })
    }

    private fun fresh(name: String) {
        activity.setContent { EmberTheme { key(name) { EmberApp(activity = activity) } } }
        pump(activity)
    }
    private fun nextNewTaskStartsWithAnEmptyFormAfterCreatingOne() {
        fresh("new-task")
        run {
            scrollUntil(activity, "Dashboard loaded") { hasAny(activity, "New task") && !ViewModelProvider(activity)[EmberViewModel::class.java].state.value.loading }
            clickAny(activity, "New task")
            await(activity, "Task editor opened") { hasText(activity, "A new commitment") }
            editFields(activity).first().config[SemanticsActions.SetText].action!!.invoke(AnnotatedString("First commitment"))
            pump(activity)
            clickText(activity, "Create task")
            scrollUntil(activity, "Created task returns to dashboard") { hasText(activity, "Tasks") && hasText(activity, "First commitment") }
            clickAny(activity, "New task")
            await(activity, "Second editor opened") { hasText(activity, "A new commitment") }
            val fields = editFields(activity)
            assertEquals("A new task must not inherit the previous task name", "", fields[0].config[SemanticsProperties.EditableText].text)
            assertEquals("", fields[1].config[SemanticsProperties.EditableText].text)
        }
    }

    private fun openingTaskNotificationWhileOnDetailsStillAllowsBackToDashboard() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        runBlocking {
            val dao = EmberStore.get(app).dao
            dao.saveTask(TaskRecord("a", "Reading", createdAt = 1))
            dao.saveTask(TaskRecord("b", "Coding", createdAt = 2))
        }
        fresh("notification")
        run {
            await(activity, "Dashboard loaded") { hasText(activity, "Today") }
            controller.newIntent(Intent().putExtra("taskId", "a"))
            await(activity, "First task opened") { hasText(activity, "Task details") && hasText(activity, "Reading") }
            controller.newIntent(Intent().putExtra("taskId", "b"))
            await(activity, "Second task opened from notification") { hasText(activity, "Task details") && hasText(activity, "Coding") }
            val back = nodes(activity).first { it.config.getOrNull(SemanticsProperties.ContentDescription)?.contains("Back") == true }
            clickable(back).config[SemanticsActions.OnClick].action!!.invoke()
            await(activity, "Back must return to dashboard, not stay on task details") { hasText(activity, "Today") && !hasText(activity, "Task details") }
        }
    }

    private fun reopeningTaskOnANewDayShowsThatDaysNote() {
        val originalZone = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("GMT-12:00"))
            val oldDay = LocalDate.now()
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+14:00"))
            val newDay = LocalDate.now()
            TimeZone.setDefault(TimeZone.getTimeZone("GMT-12:00"))
            val app = ApplicationProvider.getApplicationContext<Application>()
            runBlocking {
                val dao = EmberStore.get(app).dao
                dao.saveTask(TaskRecord("a", "Reading", createdAt = 1))
                dao.complete(CompletionRecord("a", oldDay.toString(), "UTC", "Yesterday's note"))
                dao.complete(CompletionRecord("a", newDay.toString(), "UTC", "Today's note"))
            }
            fresh("daily-note")
            app.sendBroadcast(Intent(Intent.ACTION_DATE_CHANGED))
            run {
                await(activity, "Dashboard loaded") { hasText(activity, "Today") }
                controller.newIntent(Intent().putExtra("taskId", "a"))
                await(activity, "Yesterday's detail loaded") { editFields(activity).isNotEmpty() }
                assertEquals("Yesterday's note", editFields(activity).single().config[SemanticsProperties.EditableText].text)
                editFields(activity).single().config[SemanticsActions.SetText].action!!.invoke(AnnotatedString("Unfinished draft"))
                pump(activity)
                val back = nodes(activity).first { it.config.getOrNull(SemanticsProperties.ContentDescription)?.contains("Back") == true }
                clickable(back).config[SemanticsActions.OnClick].action!!.invoke()
                await(activity, "Back to dashboard") { hasText(activity, "Today") && !hasText(activity, "Task details") }
                controller.newIntent(Intent().putExtra("taskId", "a"))
                await(activity, "Reopened on the same day") { editFields(activity).isNotEmpty() }
                assertEquals("Same-day drafts should survive navigation", "Unfinished draft",
                    editFields(activity).single().config[SemanticsProperties.EditableText].text)
                val sameDayBack = nodes(activity).first { it.config.getOrNull(SemanticsProperties.ContentDescription)?.contains("Back") == true }
                clickable(sameDayBack).config[SemanticsActions.OnClick].action!!.invoke()
                await(activity, "Back before local day changes") { hasText(activity, "Today") && !hasText(activity, "Task details") }
                TimeZone.setDefault(TimeZone.getTimeZone("GMT+14:00"))
                app.sendBroadcast(Intent(Intent.ACTION_DATE_CHANGED))
                val model = ViewModelProvider(activity)[EmberViewModel::class.java]
                await(activity, "Dashboard uses the new local date") { model.state.value.today == newDay }
                controller.newIntent(Intent().putExtra("taskId", "a"))
                await(activity, "Today's detail loaded") { editFields(activity).isNotEmpty() }
                assertEquals("Yesterday's saved editor state must not replace today's note", "Today's note",
                    editFields(activity).single().config[SemanticsProperties.EditableText].text)
            }
        } finally {
            TimeZone.setDefault(originalZone)
            ApplicationProvider.getApplicationContext<Application>().sendBroadcast(Intent(Intent.ACTION_DATE_CHANGED))
            pump(activity)
        }
    }

    private fun pump(activity: MainActivity) {
        Snapshot.sendApplyNotifications()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
        val dialogView = ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }?.window?.decorView
        listOfNotNull(activity.window.decorView, dialogView).forEach { view -> view.apply {
            measure(View.MeasureSpec.makeMeasureSpec(786, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1704, View.MeasureSpec.EXACTLY))
            layout(0, 0, 786, 1704)
            draw(android.graphics.Canvas(frame))
        } }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
    }

    private fun nextStepConnectsTaskAndFocusWithoutAwardingStreak() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val store = EmberStore.get(app)
        runBlocking { store.dao.saveTask(TaskRecord("handoff", "Learning handoff", createdAt = 0)) }
        fresh("next-step-flow")
        val model = ViewModelProvider(activity)[EmberViewModel::class.java]
        await(activity, "Handoff task loaded") { model.state.value.tasks.any { it.id == "handoff" } }
        controller.newIntent(Intent().putExtra("taskId", "handoff"))
        await(activity, "Task offers an optional next step") { hasText(activity, "Task details") && hasText(activity, "Add next step") }
        fun saveStep(text: String) {
            clickText(activity, if (hasText(activity, "Edit next step")) "Edit next step" else "Add next step")
            await(activity, "Next step editor opened") { hasText(activity, "Save next step") }
            editFields(activity).single().config[SemanticsActions.SetText].action!!.invoke(AnnotatedString(text))
            pump(activity)
            snapshot(requireNotNull(ShadowDialog.getLatestDialog().window).decorView, "v03-next-step-editor")
            clickText(activity, "Save next step")
            await(activity, "Saved next step is visible") { hasText(activity, text) && hasText(activity, "Edit next step") }
        }
        saveStep("Reproduce the failing test")
        snapshot(activity.window.decorView, "v03-next-step-detail")
        clickText(activity, "Edit next step")
        await(activity, "Editor reopened") { hasText(activity, "Save next step") }
        editFields(activity).single().config[SemanticsActions.SetText].action!!.invoke(AnnotatedString("Do not save this draft"))
        clickText(activity, "Cancel")
        assertTrue(hasText(activity, "Reproduce the failing test"))
        clickText(activity, "Start focus session")
        await(activity, "Focus shows the task's current step") { hasText(activity, "Your focus") && hasText(activity, "Reproduce the failing test") }
        clickText(activity, "Mark step done")
        await(activity, "Done closes only the next step") { currentNextStep("handoff", model.state.value.nextSteps) == null && hasText(activity, "Add next step") }
        assertTrue(model.state.value.completions.none { it.taskId == "handoff" })
        saveStep("Write baseline MAE")
        runBlocking {
            store.mutate {
                val session = store.dao.sessions().single { it.taskId == "handoff" && it.activeSlot != null }
                store.dao.saveSession(session.copy(status = SessionStatus.FINISHED, remainingMs = 0, activeSlot = null,
                    endedAtMs = System.currentTimeMillis(), alertClaimed = true))
            }
        }
        await(activity, "Finished focus keeps the next step editable") { hasText(activity, "Close without check-in") }
        saveStep("Compare MAE against baseline")
        snapshot(activity.window.decorView, "v03-next-step-finished")
        clickText(activity, "Close without check-in")
        await(activity, "Back on task details") { hasText(activity, "Task details") }
        assertTrue(model.state.value.completions.none { it.taskId == "handoff" })
        clickText(activity, "Notebook & activity")
        await(activity, "Notebook opened") { hasText(activity, "Learning notes") }
        clickText(activity, "All activity")
        snapshot(activity.window.decorView, "v03-next-step-history-top")
        val activityList = nodes(activity).first { it.config.getOrNull(SemanticsActions.ScrollToIndex)?.action != null }
        assertTrue(activityList.config[SemanticsActions.ScrollToIndex].action!!.invoke(4))
        await(activity, "Notebook includes next step history") { hasText(activity, "Next step history") }
        assertTrue(activityList.config[SemanticsActions.ScrollToIndex].action!!.invoke(7))
        await(activity, "Completed next step remains in history") { hasText(activity, "Reproduce the failing test") }
        assertTrue(hasText(activity, "Done"))
        assertFalse(hasText(activity, "No activity recorded yet."))
        snapshot(activity.window.decorView, "v03-next-step-history")
    }

    private fun missedTaskCardAndDetailResetWhileAnotherTaskContinues() {
        val originalZone = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("GMT-12:00"))
            val oldDay = LocalDate.now()
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+14:00"))
            val newDay = LocalDate.now()
            TimeZone.setDefault(TimeZone.getTimeZone("GMT-12:00"))
            val app = ApplicationProvider.getApplicationContext<Application>()
            runBlocking {
                val dao = EmberStore.get(app).dao
                dao.saveTask(TaskRecord("missed", "Missed habit", createdAt = 0))
                dao.saveTask(TaskRecord("kept", "Continuing habit", createdAt = 0))
                for (offset in 2L..5L) dao.complete(CompletionRecord("missed", newDay.minusDays(offset).toString(), "UTC"))
                for (offset in 1L..5L) dao.complete(CompletionRecord("kept", newDay.minusDays(offset).toString(), "UTC"))
            }
            fresh("streak-rollover")
            app.sendBroadcast(Intent(Intent.ACTION_DATE_CHANGED))
            val model = ViewModelProvider(activity)[EmberViewModel::class.java]
            scrollUntil(activity, "Both task cards are visible on the original day") {
                model.state.value.today == oldDay && hasText(activity, "Missed habit") && hasText(activity, "Continuing habit")
            }
            assertTrue(cardTexts("Missed habit").any { it.startsWith("4d streak") })
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+14:00"))
            app.sendBroadcast(Intent(Intent.ACTION_DATE_CHANGED))
            await(activity, "Only the missed task card resets after the day changes") {
                model.state.value.today == newDay && cardTexts("Missed habit").any { it.startsWith("0d streak") } && cardTexts("Continuing habit").any { it.startsWith("5d streak") }
            }
            controller.newIntent(Intent().putExtra("taskId", "missed"))
            await(activity, "Task detail also shows a zero current streak") { hasText(activity, "Task details") && hasText(activity, "00") }
            assertTrue(hasText(activity, "Best streak"))
            assertTrue(hasText(activity, "4"))
        } finally {
            TimeZone.setDefault(originalZone)
            ApplicationProvider.getApplicationContext<Application>().sendBroadcast(Intent(Intent.ACTION_DATE_CHANGED))
            pump(activity)
        }
    }

    private fun cardTexts(name: String): List<String> {
        val label = nodes(activity).first { it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text == name } == true }
        fun texts(node: SemanticsNode): List<String> = node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + node.children.flatMap { texts(it) }
        var ancestor = label
        while (ancestor.parent != null && texts(ancestor).none { it.contains("d streak") }) ancestor = ancestor.parent!!
        return texts(ancestor)
    }

    private fun scrollUntil(activity: MainActivity, description: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 10_000_000_000L
        var idx = 0
        do {
            pump(activity)
            if (condition()) return
            nodes(activity).firstOrNull { it.config.getOrNull(SemanticsActions.ScrollToIndex)?.action != null }?.let {
                runCatching { it.config[SemanticsActions.ScrollToIndex].action!!.invoke(idx) }
                idx = (idx + 2) % 12
            }
            Thread.sleep(10)
        } while (System.nanoTime() < deadline)
        val visible = nodes(activity).flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.joinToString { it.text }
        assertTrue("$description. Visible: $visible", condition())
    }

    private fun await(activity: MainActivity, description: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 10_000_000_000L
        do {
            pump(activity)
            if (condition()) return
            Thread.sleep(10)
        } while (System.nanoTime() < deadline)
        val visible = nodes(activity).flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.joinToString { it.text }
        assertTrue("$description. Visible: $visible", condition())
    }

    private fun nodes(activity: MainActivity): List<SemanticsNode> {
        fun root(view: View): ViewRootForTest? = if (view is ViewRootForTest) view else
            (view as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { root(group.getChildAt(it)) } }
        fun descend(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap { descend(it) }
        val view = ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }?.window?.decorView ?: activity.window.decorView
        return root(view)?.let { descend(it.semanticsOwner.unmergedRootSemanticsNode) }.orEmpty()
    }

    private fun hasText(activity: MainActivity, text: String) = nodes(activity).any {
        it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text == text } == true
    }

    private fun hasAny(activity: MainActivity, label: String) = nodes(activity).any {
        it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text == label } == true ||
            it.config.getOrNull(SemanticsProperties.ContentDescription)?.any { d -> d == label } == true
    }

    private fun clickable(node: SemanticsNode): SemanticsNode =
        if (node.config.getOrNull(SemanticsActions.OnClick)?.action != null) node else clickable(requireNotNull(node.parent))

    private fun clickText(activity: MainActivity, text: String) {
        val label = nodes(activity).first { it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text == text } == true }
        assertTrue(clickable(label).config[SemanticsActions.OnClick].action!!.invoke())
        pump(activity)
    }

    private fun clickAny(activity: MainActivity, label: String) {
        val node = nodes(activity).first {
            it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text == label } == true ||
                it.config.getOrNull(SemanticsProperties.ContentDescription)?.any { d -> d == label } == true
        }
        assertTrue(clickable(node).config[SemanticsActions.OnClick].action!!.invoke())
        pump(activity)
    }

    private fun editFields(activity: MainActivity) = nodes(activity).filter { it.config.getOrNull(SemanticsActions.SetText) != null }
}
