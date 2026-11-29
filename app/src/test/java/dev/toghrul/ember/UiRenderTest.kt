package dev.toghrul.ember

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.toghrul.ember.data.EmberState
import dev.toghrul.ember.domain.*
import dev.toghrul.ember.ui.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.Rule
import org.junit.rules.ErrorCollector
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w393dp-h852dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UiRenderTest {
    @org.junit.Before fun staticRenderFixtures() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        android.provider.Settings.Global.putFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    @get:Rule val navigationErrors = ErrorCollector()
    @Test fun applicationStartsAndRendersDashboard() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        try {
            val activity = controller.get()
            NavigationScenarios(controller, navigationErrors) { view, name -> capture(view, name) }.verify()
            val today = LocalDate.parse("2026-10-21")
            val createdAt = 1790841600000L
            val tasks = listOf(
                TaskRecord("a", "Review ML with ChatGPT", "Revisit one concept and explain it in my own words.", "learn", createdAt, 1, 0),
                TaskRecord("b", "Solve one problem", categoryId = "learn", createdAt = createdAt + 1, icon = 0, accent = 2),
                TaskRecord("c", "Read & take notes", createdAt = createdAt + 2, icon = 3, accent = 1),
                TaskRecord("d", "Build something", createdAt = createdAt + 3, icon = 5, accent = 3),
            )
            val entries = (0..11).map { CompletionRecord("a", today.minusDays(it.toLong()).toString(), "Asia/Baku") } +
                (1..4).map { CompletionRecord("b", today.minusDays(it.toLong()).toString(), "Asia/Baku") }
            val state = EmberState(tasks, listOf(CategoryRecord("learn", "Learning")), entries, today, false)
            activity.setContent { EmberTheme { Surface(color = EmberColors.Background) {
                Box(Modifier.fillMaxSize().padding(top = 24.dp, bottom = 24.dp)) { TodayScreen(state, {}, {}, {}, {}, {}, {}, {}, { _, _ -> }) }
            } } }
            capture(activity.window.decorView, "dashboard")
            capture(activity.window.decorView, "dashboard-small", 750, 1334)
            capture(activity.window.decorView, "dashboard-landscape", 1704, 786)
            activity.setContent { EmberTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                    Surface(color = EmberColors.Background) { TodayScreen(state, {}, {}, {}, {}, {}, {}, {}, { _, _ -> }) }
                }
            } }
            capture(activity.window.decorView, "dashboard-large-text")
            activity.setContent { EmberTheme { Surface(color = EmberColors.Background) {
                TaskDetail(tasks.first(), state, {}, {}, {}, {}, {})
            } } }
            capture(activity.window.decorView, "task-detail")
            activity.setContent { EmberTheme { Surface(color = EmberColors.Background) { Leaderboard(state, {}) } } }
            capture(activity.window.decorView, "leaderboard")
            val session = SessionRecord("focus", "a", startedAtMs = createdAt, segmentElapsedMs = 1000,
                bootCount = 1, deadlineWallMs = createdAt + 3000000, title = "Gradient descent",
                note = "Learned: the gradient points uphill.\nNext: derive the update rule.")
            activity.setContent { EmberTheme { Surface(color = EmberColors.Background) {
                FocusScreen(session, tasks.first(), ClockReading(createdAt, 1000, 1), null, {}, { _, _ -> }, {}, {})
            } } }
            capture(activity.window.decorView, "v02-focus")
            capture(activity.window.decorView, "v02-focus-small", 750, 1334)
            activity.setContent { EmberTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                    Surface(color = EmberColors.Background) {
                        FocusScreen(session, tasks.first(), ClockReading(createdAt, 1000, 1), null, {}, { _, _ -> }, {}, {})
                    }
                }
            } }
            capture(activity.window.decorView, "v02-focus-large-text")
            val finished = session.copy(status = SessionStatus.FINISHED, remainingMs = 0, activeSlot = null, endedAtMs = createdAt + 3000000)
            activity.setContent { EmberTheme { Surface(color = EmberColors.Background) {
                TaskNotebook(tasks.first(), state.copy(sessions = listOf(finished)), {}, {})
            } } }
            capture(activity.window.decorView, "v02-notebook")

            val step = NextStepRecord("next", "a", "Reproduce the failing case, then compare baseline MAE before changing the model.", createdAt)
            activity.setContent { EmberTheme {
                Surface(color = EmberColors.Background) {
                    Box(Modifier.fillMaxSize().padding(20.dp)) { NextStepCard("a", step, false, { _, _, _ -> }, { _, _ -> }) }
                }
            } }
            capture(activity.window.decorView, "v03-next-step-card-small", 750, 1334)
            capture(activity.window.decorView, "v03-next-step-card-landscape", 1704, 786)
            activity.setContent { EmberTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                    Surface(color = EmberColors.Background) {
                        Box(Modifier.fillMaxSize().padding(20.dp)) { NextStepCard("a", step, false, { _, _, _ -> }, { _, _ -> }) }
                    }
                }
            } }
            capture(activity.window.decorView, "v03-next-step-card-large-text")

        } finally { controller.pause().stop().destroy() }
    }

    private fun capture(view: View, name: String, width: Int = 786, height: Int = 1704) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val output = File("build/screenshots/$name.png")
        output.parentFile?.mkdirs()
        output.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        assertTrue("Rendered image must be nonempty", output.length() > 5000)
        bitmap.recycle()
    }
}
