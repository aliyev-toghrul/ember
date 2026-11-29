package dev.toghrul.ember.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.provider.Settings
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.data.EmberState
import dev.toghrul.ember.data.EmberViewModel
import dev.toghrul.ember.domain.*
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * Renders key screens to PNG for visual review on a machine without a device. Opt-in:
 * `./gradlew testDebugUnitTest --tests '*ScreenRenderTest' with EMBER_SCREENS=1 in the environment`. Output: app/build/screens.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenRenderTest {
    private val today = LocalDate.now()
    private val zone = ZoneId.systemDefault()
    private fun at(daysAgo: Long, hour: Int) = today.minusDays(daysAgo).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
    private fun focus(id: String, task: String, daysAgo: Long, minutes: Int) = SessionRecord(id, task, SessionStatus.FINISHED, SessionKind.FOCUS,
        durationMs = minutes * 60_000L, remainingMs = 0, startedAtMs = at(daysAgo, 9), activeSlot = null, activeDurationMs = minutes * 60_000L, reviewed = true)

    private val state = EmberState(
        loading = false,
        today = today,
        tasks = listOf(
            TaskRecord("ml", "Machine learning course", icon = 1, accent = 1, createdAt = 0),
            TaskRecord("cpp", "C++ problem sets", icon = 0, accent = 0, createdAt = 0),
            TaskRecord("en", "English writing", icon = 3, accent = 2, createdAt = 0),
        ),
        completions = (0L..4L).map { CompletionRecord("ml", today.minusDays(it).toString(), zone.id) } +
            listOf(CompletionRecord("cpp", today.minusDays(1).toString(), zone.id), CompletionRecord("cpp", today.toString(), zone.id)),
        sessions = listOf(focus("a", "ml", 0, 50), focus("b", "cpp", 0, 35), focus("c", "ml", 1, 90), focus("d", "ml", 2, 25),
            focus("e", "en", 4, 40), focus("f", "ml", 5, 70), focus("g", "cpp", 6, 30)) +
            (7L..60L step 2).map { focus("h$it", "ml", it, 120) },
        readingGoals = listOf(ReadingGoalRecord("dw", "Deep Work", "Cal Newport", 296, 0, today.minusDays(6).toString(), today.plusDays(9).toString(), 0)),
        readingLogs = listOf(6L to 18, 5L to 40, 3L to 71, 2L to 90, 1L to 118, 0L to 142).map { (d, p) ->
            ReadingLogRecord("l$d", "dw", today.minusDays(d).toString(), p, 0) },
    )

    private fun render(
        name: String,
        dark: Boolean,
        fontScale: Float = 1f,
        widthPx: Int? = null,
        heightPx: Int? = null,
        content: @Composable () -> Unit,
    ) {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        activity.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale)) {
                EmberTheme(darkTheme = dark) {
                    Box(Modifier.fillMaxSize().background(EmberColors.Background)) { content() }
                }
            }
        }
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val view: View = activity.window.decorView
        val w = widthPx ?: view.width
        val h = heightPx ?: view.height
        if (widthPx != null || heightPx != null) {
            view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, w, h)
            shadowOf(android.os.Looper.getMainLooper()).idle()
        }
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val out = File("build/screens").apply { mkdirs() }
        val file = File(out, "$name-${if (dark) "dark" else "light"}.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("Rendered image $name must be non-empty", file.length() > 5000)
        bitmap.recycle()
        controller.pause().stop().destroy()
    }

    @Test fun renderScreens() {
        assumeTrue(System.getenv("EMBER_SCREENS") == "1")
        val app = ApplicationProvider.getApplicationContext<Application>()
        // Keep Robolectric's paused looper from draining the focus backdrop's infinite transition.
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val model = EmberViewModel(app)
        val paused = SessionRecord("p", "ml", SessionStatus.PAUSED, SessionKind.FOCUS, durationMs = 25 * 60_000L, remainingMs = 15 * 60_000L + 42_000L,
            startedAtMs = at(0, 10), activeSlot = 1)
        for (dark in listOf(true, false)) {
            render("today", dark) {
                TodayScreen(state, {}, {}, {}, {}, {}, {}, {}, { _, _ -> }, calendar = {}, openPlanner = {}, openReading = {})
            }
            render("reading", dark) { ReadingScreen(state, model) }
            render("progress", dark) { ProgressScreen(state, model, null, {}, {}, {}, {}, calendar = {}) }
            render("analytics", dark) { AnalyticsScreen(state, model, null, {}, {}) }
            render("focus", dark) { FocusScreen(paused, state.tasks.first(), ClockReading(at(0, 10) + 600_000L, 600_000L, 1), null, {}, { _, _ -> }, {}, {}) }
            render("settings", dark) { Settings(state, model, {}, {}) }
            render("planner", dark) { PlannerScreen(state, model, {}, {}, {}) }
            render("recall", dark) { RecallScreen(state) {} }
            render("calendar", dark) { CalendarScreen(YearMonth.from(today), today, today, emptyMap(), false, null, {}, {}, {}) }
            render("task-detail", dark) { TaskDetail(state.tasks.first(), state, {}, {}, {}, {}, {}, startFocus = {}, notebook = {}) }
        }
        // Responsiveness: fontScale 1.3, fontScale 2.0, and narrow width w320dp (960px at xxhdpi).
        render("today-font13", true, fontScale = 1.3f) {
            TodayScreen(state, {}, {}, {}, {}, {}, {}, {}, { _, _ -> }, calendar = {}, openPlanner = {}, openReading = {})
        }
        render("today-font20-w320", true, fontScale = 2.0f, widthPx = 960, heightPx = 2200) {
            TodayScreen(state, {}, {}, {}, {}, {}, {}, {}, { _, _ -> }, calendar = {}, openPlanner = {}, openReading = {})
        }
        render("focus-font20-w320", true, fontScale = 2.0f, widthPx = 960, heightPx = 2200) {
            FocusScreen(paused, state.tasks.first(), ClockReading(at(0, 10) + 600_000L, 600_000L, 1), null, {}, { _, _ -> }, {}, {})
        }
        render("analytics-font20-w320", true, fontScale = 2.0f, widthPx = 960, heightPx = 2200) {
            AnalyticsScreen(state, model, null, {}, {})
        }
    }
}
