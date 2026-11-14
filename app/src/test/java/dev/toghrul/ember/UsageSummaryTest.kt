package dev.toghrul.ember

import androidx.activity.compose.setContent
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.*
import android.view.View
import android.view.ViewGroup
import android.os.Looper
import dev.toghrul.ember.domain.*
import dev.toghrul.ember.ui.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import java.time.LocalDate

@OptIn(ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],qualifiers="w393dp-h852dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UsageSummaryTest {
    private fun fixture(partial:Boolean=false):UsagePanelState {
        val range=UsageRange(0,900000)
        val uncertainty=if(partial) listOf(CoverageUncertainty(range,CoverageReason.SEED_UNKNOWN)) else emptyList()
        val coverage=UsageCoverage(listOf(range),emptyList(),uncertainty,900000,900000,900000,0,uncertainty.map{it.reason}.toSet())
        val rows=(1..4).map{AppUsageRow("android-package:app$it","app$it","App $it",600000)}
        val data=UsageDayData(DeviceDescriptor("phone"),range,rows,if(partial)0 else 900000,coverage)
        return UsagePanelState(UsageRequest("r","phone",LocalDate.of(1970,1,1),"UTC",900000),UsageAccess.GRANTED,if(partial)UsagePhase.PARTIAL else UsagePhase.READY,UsageRefresh.IDLE,data,null)
    }
    @Test fun headlineUsesDeviceUnionAndOnlyThreeRealAppRows() {
        render(fixture()) { nodes ->
            val texts=texts(nodes)
            assertTrue(texts.toString(), texts.contains("Observed foreground time"));assertTrue(texts.toString(), texts.contains("15m"))
            assertTrue(texts.toString(), texts.contains("App 1"));assertTrue(texts.toString(), texts.contains("App 3"));assertFalse(texts.contains("App 4"))
        }
    }
    @Test fun unknownEmptyReadingDoesNotClaimZeroUse() {
        render(fixture(true).copy(payload=fixture(true).payload!!.copy(apps=emptyList()))) { nodes ->
            val texts=texts(nodes)
            assertTrue(texts.toString(), texts.contains("No duration established"))
            assertTrue(texts.any{it.contains("Partial")});assertFalse(texts.contains("0m"))
        }
    }
    @Test fun setupAndRefreshInvokeIndependentActions() {
        var setups=0;var refreshes=0
        val state=fixture().copy(access=UsageAccess.OFF,phase=UsagePhase.UNAVAILABLE,payload=null)
        render(state,{refreshes++},{setups++}) { nodes ->
            val setup=nodes.first{it.config.getOrNull(SemanticsProperties.Text)?.any{t->t.text=="Set up usage"}==true}
            val target=generateSequence(setup){it.parent}.first{it.config.getOrNull(SemanticsActions.OnClick)?.action!=null}
            target.config[SemanticsActions.OnClick].action!!.invoke()
            assertEquals(1,setups);assertEquals(0,refreshes)
        }
    }
    private fun texts(nodes:List<SemanticsNode>)=nodes.flatMap{it.config.getOrNull(SemanticsProperties.Text).orEmpty()}.map{it.text}
    private fun render(state:UsagePanelState,refresh:()->Unit={},setup:()->Unit={},verify:(List<SemanticsNode>)->Unit) {
        val controller=Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup();val activity=controller.get()
        try {
            activity.setContent{EmberTheme{UsageSummary(state,refresh,setup)}}
            val bitmap=android.graphics.Bitmap.createBitmap(786,1704,android.graphics.Bitmap.Config.ARGB_8888)
            repeat(30){Thread.sleep(10);androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications();shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(40));activity.window.decorView.apply{measure(View.MeasureSpec.makeMeasureSpec(786,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1704,View.MeasureSpec.EXACTLY));layout(0,0,786,1704);draw(android.graphics.Canvas(bitmap))}}
            fun root(v:View):ViewRootForTest?=if(v is ViewRootForTest)v else (v as? ViewGroup)?.let{g->(0 until g.childCount).firstNotNullOfOrNull{root(g.getChildAt(it))}}
            fun descend(n:SemanticsNode):List<SemanticsNode> = listOf(n)+n.children.flatMap{descend(it)}
            verify(descend(requireNotNull(root(activity.window.decorView)).semanticsOwner.unmergedRootSemanticsNode))
        } finally {controller.pause().stop().destroy()}
    }
}
