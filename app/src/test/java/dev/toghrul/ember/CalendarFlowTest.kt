package dev.toghrul.ember

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.data.*
import dev.toghrul.ember.domain.*
import dev.toghrul.ember.ui.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w393dp-h852dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CalendarFlowTest {
    private lateinit var activity: MainActivity
    private var width = 786
    private val height = 1704
    private var renderFrame:Bitmap?=null

    // Keep navigation, recreation and static captures inside one Compose dispatcher sandbox.
    @Test fun savedActivityNavigatesThroughCalendarAndSurvivesRecreation() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val store = EmberStore.get(app)
        val today = LocalDate.now()
        val month = YearMonth.from(today).minusMonths(1)
        val day = month.atDay(1)
        val title = "Calendar fixture habit"
        runBlocking { withTimeout(15_000) {
            store.dao.saveTask(TaskRecord("calendar-fixture", title, createdAt = 1))
            store.dao.complete(CompletionRecord("calendar-fixture", day.toString(), ZoneId.systemDefault().id))
        } }
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        activity = controller.get()
        val dayLabel = day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH))
        fun selectedDate() = dateNode(dayLabel)?.config?.getOrNull(SemanticsProperties.Selected) == true
        try {
            await("Today opens") { has("Today") && hasAny("Calendar") }
            clickAny("Calendar")
            await("Current calendar opens") { has("Previous month") }
            await("Initial current month finishes loading") {
                val state=ViewModelProvider(activity)[DayViewModel::class.java].month.value
                state.data?.month==YearMonth.from(today) && !state.loading
            }
            activity.onBackPressedDispatcher.onBackPressed()
            scrollUntil("Today is available for a new completion") { hasAny("Complete $title today") }
            clickAny("Complete $title today")
            await("Completion is saved outside the calendar") {
                ViewModelProvider(activity)[EmberViewModel::class.java].state.value.completions.any {it.taskId=="calendar-fixture" && it.date==today.toString()}
            }
            scrollToTop()
            await("Calendar header visible") { hasAny("Calendar") }
            clickAny("Calendar")
            await("Reopening refreshes cached core records") {
                val state=ViewModelProvider(activity)[DayViewModel::class.java].month.value
                !state.loading && state.data?.markers?.get(today)?.completions==1
            }
            clickText("Previous month")
            await("Stored month marker loads") {
                val state = ViewModelProvider(activity)[DayViewModel::class.java].month.value
                state.data?.month == month && !state.loading && state.data?.markers?.get(day)?.completions == 1
            }
            await("Saved date is visible") { dateNode(dayLabel) != null }
            capture("calendar-normal")
            click(requireNotNull(dateNode(dayLabel)))
            await("Selected date reads its actual completion") { has("Day details") && has(dayLabel) && has(title) }
            controller.recreate()
            activity = controller.get()
            await("Recreation retains the selected day route") { has("Day details") && has(dayLabel) && has(title) }
            activity.onBackPressedDispatcher.onBackPressed()
            await("Back retains month and selected date") { has("Previous month") && selectedDate() }
            activity.onBackPressedDispatcher.onBackPressed()
            await("Calendar returns to Today") { has("Today") && hasAny("Calendar") }

            // Render the same persisted month at exactly 320dp and 2x text, using the existing fixture idiom.
            val data = runBlocking { withTimeout(15_000) { DayRepository(store.db).month(month, ZoneId.systemDefault()) } }
            width = 640
            activity.setContent { EmberTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                    Surface { CalendarScreen(month, day, today, data.markers, false, null, {}, {}, {}) }
                }
            } }
            await("Large-text calendar is composed") { has("Previous month") }
            val list = nodes().first { it.config.getOrNull(SemanticsActions.ScrollToIndex)?.action != null }
            assertTrue(list.config[SemanticsActions.ScrollToIndex].action!!.invoke(2))
            val shortDay = day.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH))
            await("Readable date-list fallback replaces the grid") {
                has(shortDay) && selectedDate() && has("1 completions · 0 focus sessions\n0 work · 0 Recall")
            }
            capture("calendar-320dp-2x")
        } finally { controller.pause().stop().destroy();renderFrame?.recycle() }
    }

    private fun pump() {
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
        val view = activity.window.decorView
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
        val frame=renderFrame?.takeIf {it.width==width} ?: Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888).also {renderFrame?.recycle();renderFrame=it}
        view.draw(Canvas(frame))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
    }
    private fun nodes(): List<SemanticsNode> {
        fun root(view: View): ViewRootForTest? = if (view is ViewRootForTest) view else (view as? ViewGroup)?.let { group ->
            (0 until group.childCount).firstNotNullOfOrNull { root(group.getChildAt(it)) }
        }
        fun descend(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::descend)
        return root(activity.window.decorView)?.let { descend(it.semanticsOwner.unmergedRootSemanticsNode) }.orEmpty()
    }
    private fun has(text: String) = nodes().any { node -> node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true }
    private fun hasAny(label: String) = nodes().any { node ->
        node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true ||
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it == label } == true
    }
    private fun dateNode(label: String) = nodes().firstOrNull { node ->
        node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it.startsWith("$label,") } == true
    }
    private fun click(node: SemanticsNode) {
        val target = generateSequence(node) { it.parent }.first { it.config.getOrNull(SemanticsActions.OnClick)?.action != null }
        assertTrue(target.config[SemanticsActions.OnClick].action!!.invoke()); pump()
    }
    private fun clickText(text: String) = click(nodes().first { node -> node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true })
    private fun clickAny(label: String) = click(nodes().first { node ->
        node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true ||
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it == label } == true
    })
    private fun scrollToTop() {
        nodes().firstOrNull { it.config.getOrNull(SemanticsActions.ScrollToIndex)?.action != null }?.let {
            runCatching { it.config[SemanticsActions.ScrollToIndex].action!!.invoke(0) }
            pump()
        }
    }
    private fun scrollUntil(label: String, condition: () -> Boolean) {
        val end = System.nanoTime() + 15_000_000_000L
        var idx = 0
        while (System.nanoTime() < end) {
            pump(); if (condition()) return
            nodes().firstOrNull { it.config.getOrNull(SemanticsActions.ScrollToIndex)?.action != null }?.let {
                runCatching { it.config[SemanticsActions.ScrollToIndex].action!!.invoke(idx) }
                idx = (idx + 2) % 12
            }
            Thread.sleep(10)
        }
        fail("$label. Visible: " + nodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.joinToString { it.text })
    }
    private fun await(label: String, condition: () -> Boolean) {
        val end = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < end) { pump(); if (condition()) return; Thread.sleep(10) }
        fail("$label. Visible: " + nodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.joinToString { it.text })
    }
    private fun capture(name: String) {
        val frame = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        activity.window.decorView.draw(Canvas(frame))
        val file = File("build/screenshots/$name.png"); file.parentFile!!.mkdirs()
        file.outputStream().use { assertTrue(frame.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        frame.recycle()
        assertTrue("Capture must contain rendered content", file.length() > 5000)
    }
}
