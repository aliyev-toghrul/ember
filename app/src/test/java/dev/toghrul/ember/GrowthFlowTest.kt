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
class GrowthFlowTest {
    @org.junit.Before fun staticRenderFixture() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        android.provider.Settings.Global.putFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    private val frame by lazy { Bitmap.createBitmap(786,1704,Bitmap.Config.ARGB_8888) }
    private lateinit var activity: MainActivity
    private lateinit var model: EmberViewModel
    private lateinit var store: EmberStore

    @Test fun todayFocusUnfinishedWorkRecallAndResumeUseRealPersistence() {
        val app=ApplicationProvider.getApplicationContext<Application>()
        store=EmberStore.get(app)
        runBlocking {
            store.dao.saveTask(TaskRecord("growth","ML practice",createdAt=1))
            store.dao.saveTask(TaskRecord("film","Watch film",createdAt=2))
            store.setNextStep("growth","Write a participant split",null)
            store.dao.saveSession(SessionRecord("older","growth",startedAtMs=1,status=SessionStatus.CANCELLED,activeSlot=null,reviewed=true,title="Existing EDA",note="Groups are participants"))
        }
        val controller=Robolectric.buildActivity(MainActivity::class.java).setup()
        activity=controller.get(); model=ViewModelProvider(activity)[EmberViewModel::class.java]
        try {
            scrollUntil("Today") { has("Pick up · ML practice") && !model.state.value.loading }
            click("Progress")
            scrollUntil("Progress") { has("Add a roadmap (optional)") }
            click("Add a roadmap (optional)"); scrollUntil("Task picker") { has("ML practice") }; click("ML practice")
            await("Roadmap form") { has("Create roadmap") }
            field("Outcome","Build a reliable baseline")
            field("Milestone","Participant split")
            field("Done means","No participant overlap")
            click("Save roadmap")
            scrollUntil("Roadmap saved") { model.state.value.growth.outcomes.size == 1 && has("Open roadmap") }
            click("Open roadmap")
            await("Milestone selected") { has("Continue focus") }
            capture("v04-roadmap")
            click("Continue focus")
            await("Prepare focus") { has("Before you start") }
            assertTrue(has("No participant overlap"))
            click("Start focus")
            await("Real running timer") { has("Your focus") && model.state.value.sessions.any { it.taskId == "growth" && it.activeSlot != null } }
            val sessionId=model.state.value.sessions.first { it.activeSlot != null }.id
            capture("v04-focus")
            click("Pause session"); await("Paused") { has("Resume session") }
            click("Stop and save work")
            await("Work capture") { has("Save your work") }
            field("Topic title","Split experiment")
            field("What I did / learned","Loaded and checked participant IDs")
            field("Where I got stuck (optional)","Need to inspect repeated IDs")
            field("Next step for this task","Inspect repeated IDs in split.py")
            click("Support & evidence (optional)")
            field("What I could do myself (optional)","Loaded CSV without help")
            click("Hints / explanation")
            click("Link an existing Notebook entry"); click("Existing EDA")
            capture("v04-work-capture")
            click("Save work and next step")
            await("Saved work") { has("Work record") && has("Split experiment") }
            assertTrue(model.state.value.completions.isEmpty())
            assertFalse(model.state.value.growth.milestones.single().completed)
            assertEquals("older",model.state.value.growth.work.single().sourceSessionId)
            assertEquals("Need to inspect repeated IDs",model.state.value.growth.work.single().blocker)
            capture("v04-work-result")
            click("Mark milestone complete")
            await("Explicit milestone completion") { has("Reopen milestone") }
            assertTrue(model.state.value.completions.isEmpty())
            click("Reopen milestone")
            await("Explicit reopen") { has("Mark milestone complete") }
            click("Create Recall question")
            await("Recall editor") { has("Reference answer") && has("Save question") }
            field("Question","Why split by participant?")
            field("Reference answer","Prevent participant overlap between train and validation")
            click("Tomorrow"); click("Save question")
            await("Recall practice") { has("Recall practice") && has("Your answer") }
            assertFalse(has("Prevent participant overlap between train and validation"))
            val reveal=clickable(textNode("Reveal reference"))
            assertNotNull(reveal.config.getOrNull(SemanticsProperties.Disabled))
            field("Your answer","To avoid leakage from repeated people")
            click("Reveal reference")
            await("Reference revealed") { has("Prevent participant overlap between train and validation") }
            click("Open source work")
            await("Source work") { has("Work record") }
            click("Create Recall question")
            await("Question draft from source") { has("Save question") }
            fun goBack() { val n=nodes().first { it.config.getOrNull(SemanticsProperties.ContentDescription)?.contains("Back")==true };clickable(n).config[SemanticsActions.OnClick].action!!.invoke();pump() }
            goBack();goBack()
            await("Back to original question") { has("Recall practice") && has("Why split by participant?") && has("Reference answer") }
            click("Needed help"); click("3 days")
            capture("v04-recall")
            click("Save review")
            await("Attempt saved") { model.state.value.growth.attempts.size == 1 && has("Library") }
            assertTrue(model.state.value.completions.isEmpty())
            click("Today")
            scrollUntil("Continue uses saved next step") { has("Inspect repeated IDs in split.py") }
            capture("v04-today")
            capture("v04-today-small",640,1280)
            capture("v04-today-landscape",1704,786)
            // A fresh composition must find the same persisted return point and work.
            controller.recreate(); activity=controller.get(); model=ViewModelProvider(activity)[EmberViewModel::class.java]
            scrollUntil("Recreated Today") { has("Inspect repeated IDs in split.py") }
            click("Previous work")
            await("Saved work after recreation") { has("Split experiment") && has("Loaded CSV without help") }
            assertEquals(sessionId,model.state.value.growth.work.single().sessionId)
            runBlocking {
                val before=store.snapshot()
                store.restore(BackupCodec.decode(BackupCodec.encode(before)))
                assertEquals(before.workRecords,store.dao.workRecords())
                assertEquals(before.recallAttempts,store.dao.recallAttempts())
                assertTrue(store.dao.completions().isEmpty())
            }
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
    private fun textNode(text:String)=nodes().first { it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text==text } == true }
    private fun clickable(n:SemanticsNode):SemanticsNode=if(n.config.getOrNull(SemanticsActions.OnClick)?.action!=null)n else clickable(requireNotNull(n.parent))
    private fun click(text:String) { val target=nodes().filter { it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text==text }==true }.firstNotNullOf { n -> generateSequence(n) { it.parent }.firstOrNull { it.config.getOrNull(SemanticsActions.OnClick)?.action!=null } };assertTrue(target.config[SemanticsActions.OnClick].action!!.invoke()); pump() }
    private fun field(label:String,value:String) {
        fun labelled(n:SemanticsNode):Boolean = n.config.getOrNull(SemanticsProperties.Text)?.any { it.text==label }==true || n.children.any(::labelled)
        val node=nodes().first { n -> n.config.getOrNull(SemanticsActions.SetText)!=null && labelled(n) }
        assertTrue(node.config[SemanticsActions.SetText].action!!.invoke(AnnotatedString(value)));pump()
    }
    private fun scrollUntil(label:String, condition:()->Boolean) {
        val end=System.nanoTime()+15_000_000_000L
        var idx=0
        while(System.nanoTime()<end) {
            pump()
            if(condition()) return
            val list=nodes().firstOrNull { it.config.getOrNull(SemanticsActions.ScrollToIndex)?.action!=null }
            if(list!=null) {
                runCatching { list.config[SemanticsActions.ScrollToIndex].action!!.invoke(idx) }
                idx=(idx+2)%12
            }
            Thread.sleep(10)
        }
        capture("v04-failed")
        println("MODEL STATE: ${model.state.value}")
        assertTrue("$label. Visible: "+nodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.joinToString { it.text },condition())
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
