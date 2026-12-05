package dev.toghrul.ember.ui

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import dev.toghrul.ember.data.EmberState
import dev.toghrul.ember.domain.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Homepage task columns: side by side when wide, stacked when narrow or at large font; unapproved Google lists never render. */
@OptIn(ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w393dp-h852dp-xhdpi") // density 2: px = 2 × dp
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayColumnsRenderTest {
    private val state = EmberState(
        loading = false,
        today = LocalDate.of(2026, 12, 5),
        categories = listOf(CategoryRecord("cat-p", "Projects")),
        googleTaskLists = listOf(
            GoogleTaskListRecord("list-M", "Manage", lastSyncedAtMs = 1),
            GoogleTaskListRecord("list-W", "Movie Wishlist", lastSyncedAtMs = 1),
        ),
        tasks = listOf(
            TaskRecord("g-m", "Pay the internet bill", createdAt = 1, sourceProvider = TaskSourceProvider.GOOGLE_TASKS, externalTaskId = "m", externalListId = "list-M"),
            TaskRecord("g-w", "Watch Dune Part Two", createdAt = 2, sourceProvider = TaskSourceProvider.GOOGLE_TASKS, externalTaskId = "w", externalListId = "list-W"),
            TaskRecord("g-s", "Stale cached task", createdAt = 3, sourceProvider = TaskSourceProvider.GOOGLE_TASKS, externalTaskId = "s", externalListId = "list-pruned"),
            TaskRecord("l-p", "Finish the Ember release notes", categoryId = "cat-p", createdAt = 4),
        ),
    )

    private lateinit var view: View
    private var controller: org.robolectric.android.controller.ActivityController<ComponentActivity>? = null

    // One window at a time: leftover resumed activities trade window focus and keep recomposing the root.
    @org.junit.After fun closeActivity() { controller?.pause()?.stop()?.destroy(); controller = null }

    @org.junit.Before fun disableAnimations() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        android.provider.Settings.Global.putFloat(app.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    /** Renders TodayScreen in a window of the given width and 4000dp height, then waits (bounded) for it to settle. */
    private fun render(dark: Boolean, widthPx: Int, fontScale: Float = 1f) {
        // The window itself gets the test size (density 2: px = 2 × dp; 4000dp tall so every LazyColumn item is composed).
        // Measuring the decor view by hand to a different size fights the window's own layout pass and never settles.
        org.robolectric.RuntimeEnvironment.setQualifiers("w${widthPx / 2}dp-h4000dp-xhdpi")
        closeActivity()
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().also { controller = it }.get()
        activity.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                EmberTheme(darkTheme = dark) {
                    Box(Modifier.fillMaxSize().background(EmberColors.Background)) {
                        TodayScreen(state, {}, {}, {}, {}, {}, {}, {}, { _, _ -> }, openReading = {}, onSyncGoogleTasks = {}, addTaskIn = {})
                    }
                }
            }
        }
        view = activity.window.decorView
        // Drain the main looper with a cap: a screen that never settles (a recomposition or layout loop) fails here.
        val looper = shadowOf(Looper.getMainLooper())
        val changed = mutableMapOf<String, Int>()
        val observer = androidx.compose.runtime.snapshots.Snapshot.registerApplyObserver { objs, _ ->
            objs.forEach { o -> val k = o.toString().substringBefore("@").take(120) + "@" + System.identityHashCode(o); changed[k] = (changed[k] ?: 0) + 1 }
        }
        var tasks = 0
        try { while (!looper.isIdle && tasks < 400) { looper.runOneTask(); tasks++ } } finally { observer.dispose() }
        val busiest = changed.entries.sortedByDescending { it.value }.take(6).joinToString("; ") { "${it.value}x ${it.key}" }
        assertTrue("Today screen must settle (ran $tasks main-looper tasks). Most-changed state: $busiest", looper.isIdle)
        assertEquals("Window has the test width", widthPx, view.width)
    }

    private fun nodes(): List<SemanticsNode> {
        fun root(v: View): ViewRootForTest? = if (v is ViewRootForTest) v else (v as? ViewGroup)?.let { g ->
            (0 until g.childCount).firstNotNullOfOrNull { root(g.getChildAt(it)) }
        }
        fun descend(n: SemanticsNode): List<SemanticsNode> = listOf(n) + n.children.flatMap { descend(it) }
        return root(view)?.let { descend(it.semanticsOwner.unmergedRootSemanticsNode) }.orEmpty()
    }
    private fun textNodes(text: String) = nodes().filter { it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text == text } == true }
    private fun bounds(text: String): Rect = textNodes(text).also { assertEquals("Exactly one '$text'", 1, it.size) }.single().boundsInRoot

    private fun assertContent() {
        listOf("Manage", "University", "Projects", "Pay the internet bill", "Finish the Ember release notes", "No tasks in University")
            .forEach { assertTrue("'$it' must render", textNodes(it).isNotEmpty()) }
        listOf("Watch Dune Part Two", "Stale cached task", "Movie Wishlist")
            .forEach { assertTrue("'$it' must never render", textNodes(it).isEmpty()) }
        val refresh = nodes().filter { it.config.getOrNull(SemanticsProperties.ContentDescription)?.contains("Sync Google Tasks") == true }
        assertEquals("Today's Tasks header has one Google Tasks refresh button", 1, refresh.size)
        assertTrue("Refresh button is fully on screen", refresh.single().boundsInRoot.right <= view.width + 1f)
        val adds = listOf("Manage", "University", "Projects").map { col ->
            nodes().filter { it.config.getOrNull(SemanticsProperties.ContentDescription)?.contains("Add a task to $col") == true }
        }
        adds.forEach { assertEquals("Each column has one add button", 1, it.size) }
        assertTrue("Add buttons are fully on screen", adds.all { it.single().boundsInRoot.right <= view.width + 1f })
    }

    private fun assertSideBySide() {
        val (m, u, p) = listOf(bounds("Manage"), bounds("University"), bounds("Projects"))
        assertEquals(m.top, u.top, 1f); assertEquals(u.top, p.top, 1f)
        assertTrue("Columns ordered left to right", m.left < u.left && u.left < p.left)
    }

    private fun assertStacked() {
        val (m, u, p) = listOf(bounds("Manage"), bounds("University"), bounds("Projects"))
        assertTrue("Columns stacked top to bottom", m.top < u.top && u.top < p.top)
        assertTrue("Stacked columns share the left edge", kotlin.math.abs(m.left - p.left) < 1f)
    }

    @Test fun wideLayoutShowsThreeColumnsSideBySideInLightAndDark() {
        for (dark in listOf(false, true)) {
            render(dark, widthPx = 1700) // 850dp
            assertContent(); assertSideBySide()
        }
    }

    @Test fun phoneWidthsStackColumnsInOrder() {
        for (dark in listOf(false, true)) {
            render(dark, widthPx = 786) // w393dp
            assertContent(); assertStacked()
        }
        render(dark = true, widthPx = 640) // w320dp
        assertContent(); assertStacked()
    }

    @Test fun largeFontStacksEvenOnWideScreens() {
        render(dark = false, widthPx = 1700, fontScale = 2f)
        assertContent(); assertStacked()
        render(dark = true, widthPx = 640, fontScale = 2f)
        assertContent(); assertStacked()
    }
}
