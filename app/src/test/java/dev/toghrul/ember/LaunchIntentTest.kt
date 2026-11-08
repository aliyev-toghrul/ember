package dev.toghrul.ember

import android.content.Intent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class LaunchIntentTest {
    @Test fun notificationLaunchIsConsumedOnceAcrossActivityRecreation() {
        val i=Intent().putExtra("taskId","t").putExtra("startRevision","revision").putExtra("reminderDay","2026-10-22")
        val first=consumeEmberLaunch(i)!!
        assertEquals("t",first.taskId)
        assertEquals("revision",first.revision)
        assertEquals("2026-10-22",first.day)
        assertNull(consumeEmberLaunch(i))
    }
    @Test fun openingSessionAlsoConsumesItsNavigationRequest() {
        val i=Intent().putExtra("sessionId","s")
        assertEquals("s",consumeEmberLaunch(i)!!.sessionId)
        assertNull(consumeEmberLaunch(i))
    }
}
