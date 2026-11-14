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
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.data.*
import dev.toghrul.ember.domain.*
import dev.toghrul.ember.ui.*
import dev.toghrul.ember.ui.focus.rememberFocusMotionEnabled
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

@OptIn(ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w393dp-h852dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FocusIntegrationTest {
    @org.junit.Before fun staticRenderFixtures() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        android.provider.Settings.Global.putFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    private lateinit var activity: MainActivity
    private var width = 786
    private var height = 1704

    // One lifecycle scenario per Robolectric sandbox: AndroidUiDispatcher.Main caches its Choreographer.
    @Test fun focusVisualIntegrationPreservesWorkAndRespectsMotion() {
        atmospherePreservesNoteDraftAndOnlyTheActionDispatchesOneSessionCommand()
        motionUpdatesOnSettingsChangeAndAcrossPauseResume()
        narrowLargeTextTodayAndFocusRenderWithRealLayouts()
    }

    private fun atmospherePreservesNoteDraftAndOnlyTheActionDispatchesOneSessionCommand() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        activity = controller.get()
        val session = SessionRecord("fixture", "task", status = SessionStatus.PAUSED,
            startedAtMs = 1000, remainingMs = 25 * 60_000L, generation = "fixture-generation")
        val task = TaskRecord("task", "Inspect the data split", createdAt = 1)
        val commands = mutableListOf<SessionCommand>()
        val now = ClockReading(1000, 1000, 1)
        val initialRemaining = remainingMillis(session, now)
        try {
            activity.setContent { EmberTheme { Surface {
                FocusScreen(session, task, now, null, {}, { command, done -> commands += command; done(true) }, {}, {})
            } } }
            pump()
            fun noteLabel(node: SemanticsNode): Boolean =
                node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == "Session note (optional)" } == true || node.children.any(::noteLabel)
            val note = nodes().first { it.config.getOrNull(SemanticsActions.SetText) != null && noteLabel(it) }
            assertTrue(note.config[SemanticsActions.SetText].action!!.invoke(AnnotatedString("Keep this unsaved draft")))
            pump()
            clickText("Day")
            assertFalse(FocusAppearancePreferences(activity).isNight())
            assertTrue(commands.isEmpty())
            assertEquals(initialRemaining, remainingMillis(session, now))
            assertTrue(nodes().any { it.config.getOrNull(SemanticsProperties.EditableText)?.text == "Keep this unsaved draft" })
            clickText("Resume session")
            assertEquals(listOf(SessionCommand.Resume(session.id, session.generation)), commands)
            capture("focus-day")
            clickText("Night")
            assertTrue(FocusAppearancePreferences(activity).isNight())
            capture("focus-night")
            activity.onBackPressedDispatcher.onBackPressed()
            pump()
            assertTrue(org.robolectric.shadows.ShadowDialog.getLatestDialog()?.isShowing == true)
        } finally { controller.pause().stop().destroy() }
    }

    private fun motionUpdatesOnSettingsChangeAndAcrossPauseResume() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        activity = controller.get()
        var observed: Boolean? = null
        try {
            activity.setContent {
                val enabled = rememberFocusMotionEnabled()
                SideEffect { observed = enabled }
            }
            pump(); assertEquals(true, observed)
            Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
            pump(); assertEquals(false, observed)
            Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            pump(); assertEquals(true, observed)
            controller.pause(); pump(); assertEquals(false, observed)
            Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
            controller.resume(); pump(); assertEquals(false, observed)
        } finally { controller.pause().stop().destroy() }
    }

    private fun narrowLargeTextTodayAndFocusRenderWithRealLayouts() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        activity = controller.get()
        val task = TaskRecord("task", "Read a page and write one useful note", createdAt = 1)
        val state = EmberState(tasks = listOf(task), today = LocalDate.of(2026,11,14), loading = false)
        try {
            activity.setContent { EmberTheme { Surface { TodayScreen(state, {}, {}, {}, {}, {}, {}, {}, { _, _ -> }) } } }
            pump(); capture("today-navy")
            width = 640; height = 1600
            activity.setContent { EmberTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                    Surface { TodayScreen(state, {}, {}, {}, {}, {}, {}, {}, { _, _ -> }) }
                }
            } }
            pump(); capture("today-narrow-large-text")
            assertTrue(nodes().any { it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text == "Today" } == true })
            activity.setContent { EmberTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                    Surface { FocusScreen(SessionRecord("fixture","task", status = SessionStatus.PAUSED, startedAtMs = 1000),
                        task, ClockReading(1000,1000,1), null, {}, { _, done -> done(true) }, {}, {}) }
                }
            } }
            pump(); capture("focus-narrow-large-text")
        } finally { controller.pause().stop().destroy() }
    }

    private fun pump() {
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
        val view = activity.window.decorView
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
        val frame = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(frame)); frame.recycle()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
    }
    private fun nodes(): List<SemanticsNode> {
        fun root(view: View): ViewRootForTest? = if (view is ViewRootForTest) view else (view as? ViewGroup)?.let { group ->
            (0 until group.childCount).firstNotNullOfOrNull { root(group.getChildAt(it)) }
        }
        fun descend(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap { descend(it) }
        return root(activity.window.decorView)?.let { descend(it.semanticsOwner.unmergedRootSemanticsNode) }.orEmpty()
    }
    private fun clickText(text: String) {
        val target = nodes().filter { it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text == text } == true }
            .firstNotNullOf { node -> generateSequence(node) { it.parent }.firstOrNull { it.config.getOrNull(SemanticsActions.OnClick)?.action != null } }
        assertTrue(target.config[SemanticsActions.OnClick].action!!.invoke()); pump()
    }
    private fun capture(name: String) {
        val frame = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        activity.window.decorView.draw(Canvas(frame))
        val output = File("build/screenshots/production-$name.png")
        output.parentFile!!.mkdirs()
        output.outputStream().use { assertTrue(frame.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        frame.recycle()
    }
}
