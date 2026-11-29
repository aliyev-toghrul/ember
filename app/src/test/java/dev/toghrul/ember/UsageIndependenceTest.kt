package dev.toghrul.ember

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.data.*
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.time.Duration

@OptIn(ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28], qualifiers="w393dp-h852dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UsageIndependenceTest {
    private val frame by lazy { Bitmap.createBitmap(786,1704,Bitmap.Config.ARGB_8888) }
    private lateinit var activity: MainActivity
    private lateinit var model: EmberViewModel
    private lateinit var store: EmberStore

    @Test fun deniedUsageDoesNotGateHabitCompletionOrCoreNavigation() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = AndroidUsagePreferences(app)
        prefs.write(prefs.read().copy(enabled = true, consentStartMs = System.currentTimeMillis(), collectionEpochId = "consent"))
        store = EmberStore.get(app)
        runBlocking { store.dao.saveTask(TaskRecord("independent", "Read a page", createdAt = 1)) }
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        activity = controller.get(); model = ViewModelProvider(activity)[EmberViewModel::class.java]
        try {
            scrollUntil("Habits without usage permission") { hasAny("Complete Read a page today") }
            clickAny("Complete Read a page today")
            await("Explicit habit completion") { model.state.value.completions.any { it.taskId == "independent" } }
            scrollToTop()
            await("Settings header visible") { hasAny("Settings") }
            clickAny("Settings")
            scrollUntil("Separate usage controls") { has("Phone activity") && has("Manage Usage Access") }
            assertTrue(has("Stop collection"))
            click("Stop collection")
            await("Stop persists") { has("Enable collection") }
            assertFalse(runBlocking { store.db.usageDao().localSource()!! }.enabled)
            activity.onBackPressedDispatcher.onBackPressed(); pump()
            scrollUntil("Focus button visible") { hasAny("Focus on Read a page") }
            clickAny("Focus on Read a page")
            await("Focus preparation without tracking") { has("Before you start") }
            activity.onBackPressedDispatcher.onBackPressed(); pump(); click("Progress")
            scrollUntil("Progress without tracking") { has("Add a roadmap (optional)") }
            click("Recall")
            await("Recall without tracking") { has("Library") }
        } finally { controller.pause().stop().destroy() }
    }

    private fun pump() {
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
        val v=activity.window.decorView
        v.measure(View.MeasureSpec.makeMeasureSpec(786,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1704,View.MeasureSpec.EXACTLY))
        v.layout(0,0,786,1704)
        v.draw(Canvas(frame))
        ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }?.window?.decorView?.let { d ->
            d.measure(View.MeasureSpec.makeMeasureSpec(786,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1704,View.MeasureSpec.EXACTLY));d.layout(0,0,786,1704);d.draw(Canvas(frame))
        }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
    }
    private fun nodes(): List<SemanticsNode> {
        fun root(v: View): ViewRootForTest? = if(v is ViewRootForTest) v else (v as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { root(group.getChildAt(it)) } }
        fun descend(n: SemanticsNode): List<SemanticsNode> = listOf(n)+n.children.flatMap { descend(it) }
        val view=ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }?.window?.decorView ?: activity.window.decorView
        return root(view)?.let { descend(it.semanticsOwner.unmergedRootSemanticsNode) }.orEmpty()
    }
    private fun has(text:String)=nodes().any { it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text==text } == true }
    private fun hasAny(label:String)=nodes().any {
        it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text==label } == true ||
            it.config.getOrNull(SemanticsProperties.ContentDescription)?.any { d -> d==label } == true
    }
    private fun textNode(text:String)=nodes().first { it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text==text } == true }
    private fun clickable(n:SemanticsNode):SemanticsNode=if(n.config.getOrNull(SemanticsActions.OnClick)?.action!=null)n else clickable(requireNotNull(n.parent))
    private fun click(text:String) { val target=nodes().filter { it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text==text }==true }.firstNotNullOf { n -> generateSequence(n) { it.parent }.firstOrNull { it.config.getOrNull(SemanticsActions.OnClick)?.action!=null } };assertTrue(target.config[SemanticsActions.OnClick].action!!.invoke()); pump() }
    private fun clickAny(label:String) {
        val target=nodes().filter {
            it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text==label }==true ||
                it.config.getOrNull(SemanticsProperties.ContentDescription)?.any { d -> d==label }==true
        }.firstNotNullOf { n -> generateSequence(n) { it.parent }.firstOrNull { it.config.getOrNull(SemanticsActions.OnClick)?.action!=null } }
        assertTrue(target.config[SemanticsActions.OnClick].action!!.invoke()); pump()
    }
    private fun scrollToTop() {
        nodes().firstOrNull { it.config.getOrNull(SemanticsActions.ScrollToIndex)?.action!=null }?.let {
            runCatching { it.config[SemanticsActions.ScrollToIndex].action!!.invoke(0) }; pump()
        }
    }
    private fun scrollUntil(label:String, condition:()->Boolean) {
        val end=System.nanoTime()+15_000_000_000L
        var idx=0
        while(System.nanoTime()<end) {
            pump(); if(condition()) return
            nodes().firstOrNull { it.config.getOrNull(SemanticsActions.ScrollToIndex)?.action!=null }?.let {
                runCatching { it.config[SemanticsActions.ScrollToIndex].action!!.invoke(idx) }
                idx=(idx+2)%12
            }
            Thread.sleep(10)
        }
        capture("v04-failed")
        println("MODEL STATE: ${model.state.value}")
        assertTrue("$label. Visible: "+nodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.joinToString { it.text },condition())
    }
    private fun field(label:String,value:String) {
        fun labelled(n:SemanticsNode):Boolean = n.config.getOrNull(SemanticsProperties.Text)?.any { it.text==label }==true || n.children.any(::labelled)
        val node=nodes().first { n -> n.config.getOrNull(SemanticsActions.SetText)!=null && labelled(n) }
        assertTrue(node.config[SemanticsActions.SetText].action!!.invoke(AnnotatedString(value)));pump()
    }
    private fun await(label:String, condition:()->Boolean) {
        val end=System.nanoTime()+15_000_000_000L
        while(System.nanoTime()<end) { pump();if(condition())return;Thread.sleep(10) }
        capture("v04-failed")
        println("MODEL STATE: ${model.state.value}")
        assertTrue("$label. Visible: "+nodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.joinToString { it.text },condition())
    }
    private fun capture(name:String,width:Int=786,height:Int=1704) {
        val view=activity.window.decorView
        view.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));view.layout(0,0,width,height)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);view.draw(Canvas(bitmap))
        val file=File("build/screenshots/$name.png");file.parentFile!!.mkdirs();file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) };bitmap.recycle();pump()
    }
}
